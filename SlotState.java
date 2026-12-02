import java.util.Optional;

interface SlotState {
    boolean canAccommodate(ParkingSlot slot, Vehicle vehicle);
    // Atomic transition: true only if this thread won the free -> occupied CAS
    boolean tryOccupy(ParkingSlot slot, Vehicle vehicle);
    // Atomic transition: empty unless this thread won the occupied -> free CAS
    Optional<Vehicle> tryRelease(ParkingSlot slot);
    boolean isAvailable();
}
