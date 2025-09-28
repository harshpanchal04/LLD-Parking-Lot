import java.util.*;
import java.util.Objects;

public class ParkingSlot {
    private final SlotAddress address;
    private final SlotType slotType;
    private final Set<SlotFeature> features;
    private SlotState currentState;
    
    public ParkingSlot(SlotAddress address, SlotType slotType, Set<SlotFeature> features) {
        this.address = Objects.requireNonNull(address);
        this.slotType = Objects.requireNonNull(slotType);
        this.features = EnumSet.copyOf(features);
        this.currentState = new AvailableState();
    }
    
    // State transition methods
    public boolean canAccommodate(Vehicle vehicle) {
        return currentState.canAccommodate(this, vehicle);
    }
    
    public void parkVehicle(Vehicle vehicle) {
        currentState.parkVehicle(this, vehicle);
    }
    
    public Vehicle removeVehicle() {
        return currentState.removeVehicle(this);
    }
    
    public boolean isAvailable() {
        return currentState.isAvailable();
    }
    
    void setState(SlotState state) {
        this.currentState = state;
    }
    
    // Getters
    public SlotAddress getAddress() { return address; }
    public SlotType getSlotType() { return slotType; }
    public Set<SlotFeature> getFeatures() { return EnumSet.copyOf(features); }
    public SlotState getCurrentState() { return currentState; }
}