import java.util.Objects;

public final class SlotAddress {
    private final int floor;
    private final String slotId;
    
    public SlotAddress(int floor, String slotId) {
        this.floor = floor;
        this.slotId = Objects.requireNonNull(slotId);
    }
    
    public int getFloor() { return floor; }
    public String getSlotId() { return slotId; }
    
    // Distance calculation for nearest slot allocation
    public double distanceFromEntrance() {
        return floor * 10.0 + Integer.parseInt(slotId.replaceAll("[^0-9]", ""));
    }
    
    @Override
    public String toString() {
        return "Floor " + floor + ", Slot " + slotId;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SlotAddress)) return false;
        SlotAddress that = (SlotAddress) o;
        return floor == that.floor && slotId.equals(that.slotId);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(floor, slotId);
    }
}