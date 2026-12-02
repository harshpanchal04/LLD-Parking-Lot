import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ParkingSlotTest {
    private static ParkingSlot slot() {
        return ParkingSlotFactory.createRegularSlot(new SlotAddress(0, "A1"), SlotType.CAR);
    }

    private static Vehicle car(String n) {
        return new Vehicle(n, VehicleType.CAR, false);
    }

    @Test
    void tryOccupyFailsOnOccupiedSlot() {
        ParkingSlot s = slot();
        assertTrue(s.tryOccupy(car("A")));
        assertFalse(s.tryOccupy(car("B")));
        assertEquals("A", ((OccupiedState) s.getCurrentState()).getParkedVehicle().getVehicleNumber());
    }

    @Test
    void tryOccupyRejectsVehicleThatDoesNotFit() {
        ParkingSlot s = slot();
        assertFalse(s.tryOccupy(new Vehicle("T", VehicleType.TRUCK, false)));
        assertTrue(s.isAvailable());
    }

    @Test
    void doubleReleaseIsSafe() {
        ParkingSlot s = slot();
        s.tryOccupy(car("A"));
        assertTrue(s.release().isPresent());
        assertTrue(s.release().isEmpty());
        assertTrue(s.isAvailable());
        assertTrue(s.tryOccupy(car("B")));
    }

    @Test
    void releaseOnFreeSlotIsNoOp() {
        ParkingSlot s = slot();
        assertTrue(s.release().isEmpty());
        assertTrue(s.isAvailable());
    }
}
