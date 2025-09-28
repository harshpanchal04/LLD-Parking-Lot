interface SlotState {
    boolean canAccommodate(ParkingSlot slot, Vehicle vehicle);
    void parkVehicle(ParkingSlot slot, Vehicle vehicle);
    Vehicle removeVehicle(ParkingSlot slot);
    boolean isAvailable();
}