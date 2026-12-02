import java.util.*;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public class ParkingSlot {
    private final SlotAddress address;
    private final SlotType slotType;
    private final Set<SlotFeature> features;
    private final AtomicReference<SlotState> currentState;
    
    public ParkingSlot(SlotAddress address, SlotType slotType, Set<SlotFeature> features) {
        this.address = Objects.requireNonNull(address);
        this.slotType = Objects.requireNonNull(slotType);
        this.features = EnumSet.copyOf(features);
        this.currentState = new AtomicReference<>(new AvailableState());
    }
    
    // State transition methods
    public boolean canAccommodate(Vehicle vehicle) {
        return currentState.get().canAccommodate(this, vehicle);
    }
    
    // Lock-free free -> occupied. False if the slot is taken, lost the race, or cannot fit the vehicle.
    public boolean tryOccupy(Vehicle vehicle) {
        return currentState.get().tryOccupy(this, vehicle);
    }
    
    // Lock-free occupied -> free. Empty if the slot was already free (double release is a no-op).
    public Optional<Vehicle> release() {
        return currentState.get().tryRelease(this);
    }
    
    public boolean isAvailable() {
        return currentState.get().isAvailable();
    }
    
    boolean compareAndSetState(SlotState expected, SlotState next) {
        return currentState.compareAndSet(expected, next);
    }
    
    // Getters
    public SlotAddress getAddress() { return address; }
    public SlotType getSlotType() { return slotType; }
    public Set<SlotFeature> getFeatures() { return EnumSet.copyOf(features); }
    public SlotState getCurrentState() { return currentState.get(); }
}