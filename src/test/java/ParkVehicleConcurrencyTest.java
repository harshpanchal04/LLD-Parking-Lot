import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.RepeatedTest;

class ParkVehicleConcurrencyTest {
    private static final int SLOTS = 10;
    private static final int THREADS = 50;

    static ParkingLotSystem lot(int slots) {
        ParkingLotSystem.Builder b = new ParkingLotSystem.Builder().addFloor(0);
        for (int i = 1; i <= slots; i++) {
            b.addSlot(0, new SlotAddress(0, "A" + i), SlotType.CAR);
        }
        return b.build();
    }

    static Vehicle car(String n) {
        return new Vehicle(n, VehicleType.CAR, false);
    }

    @RepeatedTest(100)
    void fiftyThreadsTenSlots() throws Exception {
        ParkingLotSystem lot = lot(SLOTS);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Optional<ParkingTicket>>> results = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            final int n = i;
            results.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return lot.parkVehicle(car("V-" + n), "G1");
            }));
        }
        ready.await();
        start.countDown();

        List<ParkingTicket> tickets = new ArrayList<>();
        int rejections = 0;
        for (Future<Optional<ParkingTicket>> f : results) {
            Optional<ParkingTicket> t = f.get(10, TimeUnit.SECONDS); // any thrown exception fails the test
            if (t.isPresent()) tickets.add(t.get()); else rejections++;
        }
        pool.shutdownNow();

        Set<SlotAddress> slots = new HashSet<>();
        for (ParkingTicket t : tickets) slots.add(t.getSlotAddress());

        assertEquals(SLOTS, tickets.size(), "tickets issued");
        assertEquals(THREADS - SLOTS, rejections, "clean rejections");
        assertEquals(SLOTS, slots.size(), "distinct slots, none occupied twice");
        assertEquals(SLOTS, lot.getOccupiedSlots());
        assertEquals(0, lot.getAvailableSlots());
    }

    @RepeatedTest(50)
    void concurrentExitAndParkKeepsCountsConsistent() throws Exception {
        ParkingLotSystem lot = lot(SLOTS);
        List<ParkingTicket> initial = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) initial.add(lot.parkVehicle(car("I-" + i), "G1").get());

        int exits = 5;
        int parkers = 15;
        ExecutorService pool = Executors.newFixedThreadPool(exits * 2 + parkers);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger exited = new AtomicInteger();
        List<Future<Optional<ParkingTicket>>> parks = new ArrayList<>();
        List<Future<?>> others = new ArrayList<>();

        for (int i = 0; i < exits; i++) {
            final String id = initial.get(i).getTicketId();
            // two threads race to exit the same ticket: exactly one may succeed
            for (int k = 0; k < 2; k++) {
                others.add(pool.submit(() -> {
                    start.await();
                    if (lot.exitVehicle(id).isPresent()) exited.incrementAndGet();
                    return null;
                }));
            }
        }
        for (int i = 0; i < parkers; i++) {
            final int n = i;
            parks.add(pool.submit(() -> {
                start.await();
                return lot.parkVehicle(car("P-" + n), "G2");
            }));
        }
        start.countDown();
        for (Future<?> f : others) f.get(10, TimeUnit.SECONDS);

        List<ParkingTicket> live = new ArrayList<>(initial.subList(exits, SLOTS));
        for (Future<Optional<ParkingTicket>> f : parks) f.get(10, TimeUnit.SECONDS).ifPresent(live::add);
        pool.shutdownNow();

        assertEquals(exits, exited.get(), "each ticket exits exactly once");
        Set<SlotAddress> addresses = new HashSet<>();
        for (ParkingTicket t : live) addresses.add(t.getSlotAddress());
        assertEquals(live.size(), addresses.size(), "no two live tickets share a slot");
        assertEquals(live.size(), lot.getOccupiedSlots(), "occupied count matches live tickets");
        assertEquals(SLOTS - live.size(), lot.getAvailableSlots());
        assertTrue(live.size() <= SLOTS);
    }
}
