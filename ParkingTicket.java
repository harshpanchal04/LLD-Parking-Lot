import java.time.LocalDateTime;
import java.util.Objects;

public final class ParkingTicket {
    private final String ticketId;
    private final Vehicle vehicle;
    private final SlotAddress slotAddress;
    private final LocalDateTime entryTime;
    private final String entryGate;
    
    public ParkingTicket(String ticketId, Vehicle vehicle, SlotAddress slotAddress, 
                        LocalDateTime entryTime, String entryGate) {
        this.ticketId = Objects.requireNonNull(ticketId);
        this.vehicle = Objects.requireNonNull(vehicle);
        this.slotAddress = Objects.requireNonNull(slotAddress);
        this.entryTime = Objects.requireNonNull(entryTime);
        this.entryGate = Objects.requireNonNull(entryGate);
    }
    
    public String getTicketId() { return ticketId; }
    public Vehicle getVehicle() { return vehicle; }
    public SlotAddress getSlotAddress() { return slotAddress; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public String getEntryGate() { return entryGate; }
    
    @Override
    public String toString() {
        return "Ticket: " + ticketId + "\nVehicle: " + vehicle + 
               "\nSlot: " + slotAddress + "\nEntry: " + entryTime + 
               " via " + entryGate;
    }
}