import java.util.Objects;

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
    public void parkVehicle(ParkingSlot slot, Vehicle vehicle) {
        throw new IllegalStateException("Slot is already occupied");
    }
    
    @Override
    public Vehicle removeVehicle(ParkingSlot slot) {
        slot.setState(new AvailableState());
        return parkedVehicle;
    }
    
    @Override
    public boolean isAvailable() {
        return false;
    }
    
    public Vehicle getParkedVehicle() {
        return parkedVehicle;
    }
}