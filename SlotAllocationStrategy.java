import java.util.*;

public interface SlotAllocationStrategy {
    Optional<ParkingSlot> findSlot(List<ParkingSlot> availableSlots, Vehicle vehicle);
    String getStrategyName();
}