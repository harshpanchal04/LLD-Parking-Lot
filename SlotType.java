enum SlotType {
    MOTORCYCLE(1, 2.0), CAR(2, 5.0), LARGE(3, 8.0), EXTRA_LARGE(4, 12.0);
    
    private final int capacity;
    private final double baseRate;
    
    SlotType(int capacity, double baseRate) {
        this.capacity = capacity;
        this.baseRate = baseRate;
    }
    
    public int getCapacity() { return capacity; }
    public double getBaseRate() { return baseRate; }
    
    public boolean canAccommodate(VehicleType vehicleType) {
        return this.capacity >= vehicleType.getSizeRequirement();
    }
}