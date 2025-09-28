class AvailableState implements SlotState {
    @Override
    public boolean canAccommodate(ParkingSlot slot, Vehicle vehicle) {
        boolean sizeMatch = slot.getSlotType().canAccommodate(vehicle.getType());
        boolean evMatch = !vehicle.isElectric() || 
                         slot.getFeatures().contains(SlotFeature.EV_CHARGING);
        return sizeMatch && evMatch;
    }
    
    @Override
    public void parkVehicle(ParkingSlot slot, Vehicle vehicle) {
        if (!canAccommodate(slot, vehicle)) {
            throw new IllegalStateException("Vehicle cannot be accommodated in this slot");
        }
        slot.setState(new OccupiedState(vehicle));
    }
    
    @Override
    public Vehicle removeVehicle(ParkingSlot slot) {
        throw new IllegalStateException("No vehicle to remove from available slot");
    }
    
    @Override
    public boolean isAvailable() {
        return true;
    }
}