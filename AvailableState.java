import java.util.Optional;

class AvailableState implements SlotState {
    @Override
    public boolean canAccommodate(ParkingSlot slot, Vehicle vehicle) {
        boolean sizeMatch = slot.getSlotType().canAccommodate(vehicle.getType());
        boolean evMatch = !vehicle.isElectric() || 
                         slot.getFeatures().contains(SlotFeature.EV_CHARGING);
        return sizeMatch && evMatch;
    }
    
    @Override
    public boolean tryOccupy(ParkingSlot slot, Vehicle vehicle) {
        if (!canAccommodate(slot, vehicle)) {
            return false;
        }
        return slot.compareAndSetState(this, new OccupiedState(vehicle));
    }
    
    @Override
    public Optional<Vehicle> tryRelease(ParkingSlot slot) {
        return Optional.empty();
    }
    
    @Override
    public boolean isAvailable() {
        return true;
    }
}