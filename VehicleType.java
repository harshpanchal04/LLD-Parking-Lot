enum VehicleType {
    MOTORCYCLE(1), CAR(2), SUV(3), TRUCK(4);
    
    private final int sizeRequirement;
    
    VehicleType(int sizeRequirement) {
        this.sizeRequirement = sizeRequirement;
    }
    
    public int getSizeRequirement() { return sizeRequirement; }
}