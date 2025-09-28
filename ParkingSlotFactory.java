import java.util.*;

public class ParkingSlotFactory {
    public static ParkingSlot createSlot(SlotAddress address, SlotType type, SlotFeature... features) {
        Set<SlotFeature> featureSet = features.length > 0 ? 
            EnumSet.of(features[0], features) : EnumSet.noneOf(SlotFeature.class);
        return new ParkingSlot(address, type, featureSet);
    }
    
    public static ParkingSlot createEVSlot(SlotAddress address, SlotType type) {
        return createSlot(address, type, SlotFeature.EV_CHARGING);
    }
    
    public static ParkingSlot createRegularSlot(SlotAddress address, SlotType type) {
        return createSlot(address, type);
    }
}