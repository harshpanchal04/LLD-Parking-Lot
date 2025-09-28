import java.util.*;

public class NearestSlotStrategy implements SlotAllocationStrategy {
    @Override
    public Optional<ParkingSlot> findSlot(List<ParkingSlot> availableSlots, Vehicle vehicle) {
        return availableSlots.stream()
            .filter(slot -> slot.canAccommodate(vehicle))
            .min(Comparator.comparing(slot -> slot.getAddress().distanceFromEntrance()));
    }
    
    @Override
    public String getStrategyName() {
        return "Nearest Available Slot";
    }
}