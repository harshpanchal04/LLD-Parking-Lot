import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class ParkingLotSystemTest {
    static class CountingObserver implements ParkingEventObserver {
        final AtomicInteger available = new AtomicInteger();
        final AtomicInteger full = new AtomicInteger();
        public void onVehicleParked(ParkingTicket t) {}
        public void onVehicleExited(ParkingTicket t, double fee) {}
        public void onParkingFull() { full.incrementAndGet(); }
        public void onParkingAvailable() { available.incrementAndGet(); }
    }

    static Vehicle car(String n) {
        return new Vehicle(n, VehicleType.CAR, false);
    }

    @Test
    void nullGateIsRejectedAndSlotStaysFree() {
        ParkingLotSystem lot = ParkVehicleConcurrencyTest.lot(1);
        assertThrows(NullPointerException.class, () -> lot.parkVehicle(car("A"), null));
        assertThrows(NullPointerException.class, () -> lot.parkVehicle(null, "G1"));
        assertEquals(1, lot.getAvailableSlots());
        assertTrue(lot.parkVehicle(car("A"), "G1").isPresent());
    }

    @Test
    void throwingObserverRollsBackSlotAndTicket() {
        ParkingEventObserver bad = new CountingObserver() {
            @Override public void onVehicleParked(ParkingTicket t) { throw new IllegalStateException("boom"); }
        };
        ParkingLotSystem lot = new ParkingLotSystem.Builder().addFloor(0)
            .addSlot(0, new SlotAddress(0, "A1"), SlotType.CAR).addObserver(bad).build();
        assertThrows(IllegalStateException.class, () -> lot.parkVehicle(car("A"), "G1"));
        assertEquals(1, lot.getAvailableSlots());
        assertEquals(0, lot.getOccupiedSlots());
        assertTrue(lot.exitVehicle("TKT000001").isEmpty(), "no ticket left registered");
    }

    @Test
    void builderIsOneShot() {
        ParkingLotSystem.Builder b = new ParkingLotSystem.Builder().addFloor(0)
            .addSlot(0, new SlotAddress(0, "A1"), SlotType.CAR);
        ParkingLotSystem lot = b.build();
        assertThrows(IllegalStateException.class, b::build);
        assertThrows(IllegalStateException.class, () -> b.addSlot(0, new SlotAddress(0, "A2"), SlotType.CAR));
        assertThrows(IllegalStateException.class, () -> b.addObserver(new CountingObserver()));
        assertEquals(1, lot.getTotalSlots());
    }

    @Test
    void fullFiresOnlyWhenVehicleFitSomewhereButRaceWasLost() {
        CountingObserver obs = new CountingObserver();
        ParkingLotSystem lot = new ParkingLotSystem.Builder().addFloor(0)
            .addSlot(0, new SlotAddress(0, "A1"), SlotType.CAR).addObserver(obs).build();
        // truck never fits, no CAS lost: no full event
        assertTrue(lot.parkVehicle(new Vehicle("T", VehicleType.TRUCK, false), "G1").isEmpty());
        assertEquals(0, obs.full.get());
        assertTrue(lot.parkVehicle(car("A"), "G1").isPresent());
        assertTrue(lot.parkVehicle(car("B"), "G1").isEmpty());
        assertEquals(1, obs.full.get());
    }

    // Every thread has a slot available, so every thread must get one: the retry path must not give up
    @RepeatedTest(100)
    void tenThreadsTenSlotsAllGetTickets() throws Exception {
        ParkingLotSystem lot = ParkVehicleConcurrencyTest.lot(10);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Optional<ParkingTicket>>> fs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            final int n = i;
            fs.add(pool.submit(() -> { start.await(); return lot.parkVehicle(car("V" + n), "G1"); }));
        }
        start.countDown();
        Set<SlotAddress> slots = new HashSet<>();
        for (Future<Optional<ParkingTicket>> f : fs) {
            Optional<ParkingTicket> t = f.get(10, TimeUnit.SECONDS);
            assertTrue(t.isPresent(), "a slot was free for every thread");
            slots.add(t.get().getSlotAddress());
        }
        pool.shutdownNow();
        assertEquals(10, slots.size());
    }

    // Two concurrent exits from a full lot: onParkingAvailable must fire exactly once (0 -> 1 transition)
    @RepeatedTest(100)
    void availableFiresExactlyOnceOnConcurrentExits() throws Exception {
        CountingObserver obs = new CountingObserver();
        ParkingLotSystem lot = new ParkingLotSystem.Builder().addFloor(0)
            .addSlot(0, new SlotAddress(0, "A1"), SlotType.CAR)
            .addSlot(0, new SlotAddress(0, "A2"), SlotType.CAR)
            .addObserver(obs).build();
        String t1 = lot.parkVehicle(car("A"), "G1").get().getTicketId();
        String t2 = lot.parkVehicle(car("B"), "G1").get().getTicketId();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> fs = new ArrayList<>();
        for (String id : new String[] {t1, t2}) {
            fs.add(pool.submit(() -> { start.await(); return lot.exitVehicle(id); }));
        }
        start.countDown();
        for (Future<?> f : fs) f.get(10, TimeUnit.SECONDS);
        pool.shutdownNow();
        assertEquals(1, obs.available.get());
        assertEquals(2, lot.getAvailableSlots());
    }
}
