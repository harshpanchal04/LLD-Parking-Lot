import java.util.Objects;
import java.util.Optional;

class OccupiedState implements SlotState {
    private final Vehicle parkedVehicle;
    
    public OccupiedState(Vehicle vehicle) {
        this.parkedVehicle = Objects.requireNonNull(vehicle);
    }
    
    @Override
    public boolean canAccommodate(ParkingSlot slot, Vehicle vehicle) {
        return false;
    }
    
    @Override
    public boolean tryOccupy(ParkingSlot slot, Vehicle vehicle) {
        return false;
    }
    
    @Override
    public Optional<Vehicle> tryRelease(ParkingSlot slot) {
        if (slot.compareAndSetState(this, new AvailableState())) {
            return Optional.of(parkedVehicle);
        }
        return Optional.empty();
    }
    
    @Override
    public boolean isAvailable() {
        return false;
    }
    
    public Vehicle getParkedVehicle() {
        return parkedVehicle;
    }
}