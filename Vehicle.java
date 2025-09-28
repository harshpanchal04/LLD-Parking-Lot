import java.util.Objects;

public final class Vehicle {
    private final String vehicleNumber;
    private final VehicleType type;
    private final boolean isElectric;
    
    public Vehicle(String vehicleNumber, VehicleType type, boolean isElectric) {
        this.vehicleNumber = Objects.requireNonNull(vehicleNumber);
        this.type = Objects.requireNonNull(type);
        this.isElectric = isElectric;
    }
    
    public String getVehicleNumber() { return vehicleNumber; }
    public VehicleType getType() { return type; }
    public boolean isElectric() { return isElectric; }
    
    @Override
    public String toString() {
        return vehicleNumber + " (" + type + (isElectric ? ", EV" : "") + ")";
    }
}