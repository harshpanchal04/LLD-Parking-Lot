import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.time.*;
import java.util.Objects;

public class ParkingLotSystem {
    private final Map<Integer, List<ParkingSlot>> floorSlots;
    private final Map<String, ParkingTicket> activeTickets;
    private final List<ParkingEventObserver> observers;
    private final AtomicLong ticketCounter;
    private PricingStrategy pricingStrategy;
    private SlotAllocationStrategy allocationStrategy;
    
    public ParkingLotSystem() {
        this.floorSlots = new ConcurrentHashMap<>();
        this.activeTickets = new ConcurrentHashMap<>();
        this.observers = new ArrayList<>();
        this.ticketCounter = new AtomicLong(1);
        this.pricingStrategy = new StandardPricingStrategy();
        this.allocationStrategy = new NearestSlotStrategy();
    }
    
    // Builder pattern for initialization
    public static class Builder {
        private final ParkingLotSystem system = new ParkingLotSystem();
        
        public Builder addFloor(int floorNumber) {
            system.floorSlots.put(floorNumber, new ArrayList<>());
            return this;
        }
        
        public Builder addSlot(int floor, SlotAddress address, SlotType type, SlotFeature... features) {
            ParkingSlot slot = ParkingSlotFactory.createSlot(address, type, features);
            system.floorSlots.computeIfAbsent(floor, k -> new ArrayList<>()).add(slot);
            return this;
        }
        
        public Builder withPricingStrategy(PricingStrategy strategy) {
            system.pricingStrategy = strategy;
            return this;
        }
        
        public Builder withAllocationStrategy(SlotAllocationStrategy strategy) {
            system.allocationStrategy = strategy;
            return this;
        }
        
        public Builder addObserver(ParkingEventObserver observer) {
            system.observers.add(observer);
            return this;
        }
        
        public ParkingLotSystem build() {
            return system;
        }
    }
    
    public Optional<ParkingTicket> parkVehicle(Vehicle vehicle, String entryGate) {
        List<ParkingSlot> availableSlots = getAllAvailableSlots();
        
        if (availableSlots.isEmpty()) {
            notifyObservers(observer -> observer.onParkingFull());
            return Optional.empty();
        }
        
        // Pick a candidate, claim it with CAS; if another thread won it, retry with the next candidate
        ParkingSlot slot = null;
        while (slot == null && !availableSlots.isEmpty()) {
            Optional<ParkingSlot> selectedSlot = allocationStrategy.findSlot(availableSlots, vehicle);
            if (selectedSlot.isEmpty()) {
                return Optional.empty();
            }
            if (selectedSlot.get().tryOccupy(vehicle)) {
                slot = selectedSlot.get();
            } else {
                availableSlots = new ArrayList<>(availableSlots);
                availableSlots.remove(selectedSlot.get());
            }
        }
        
        if (slot == null) {
            notifyObservers(observer -> observer.onParkingFull());
            return Optional.empty();
        }
        
        // Ticket is only built after the slot CAS succeeded, so ticket and slot cannot diverge
        String ticketId = "TKT" + String.format("%06d", ticketCounter.getAndIncrement());
        ParkingTicket ticket = new ParkingTicket(
            ticketId, vehicle, slot.getAddress(), LocalDateTime.now(), entryGate
        );
        
        activeTickets.put(ticketId, ticket);
        notifyObservers(observer -> observer.onVehicleParked(ticket));
        
        return Optional.of(ticket);
    }
    
    public Optional<Double> exitVehicle(String ticketId) {
        ParkingTicket ticket = activeTickets.remove(ticketId);
        if (ticket == null) {
            return Optional.empty();
        }
        
        Optional<ParkingSlot> slot = findSlotByAddress(ticket.getSlotAddress());
        if (slot.isEmpty()) {
            return Optional.empty();
        }
        
        if (slot.get().release().isEmpty()) {
            return Optional.empty();
        }
        LocalDateTime exitTime = LocalDateTime.now();
        double fee = pricingStrategy.calculateFee(ticket, exitTime);
        
        notifyObservers(observer -> observer.onVehicleExited(ticket, fee));
        
        // Check if parking became available from full
        if (getAllAvailableSlots().size() == 1) { // Was full, now has 1 slot
            notifyObservers(observer -> observer.onParkingAvailable());
        }
        
        return Optional.of(fee);
    }
    
    // Strategy pattern setters for runtime changes
    public void setPricingStrategy(PricingStrategy strategy) {
        this.pricingStrategy = Objects.requireNonNull(strategy);
    }
    
    public void setAllocationStrategy(SlotAllocationStrategy strategy) {
        this.allocationStrategy = Objects.requireNonNull(strategy);
    }
    
    private List<ParkingSlot> getAllAvailableSlots() {
        return floorSlots.values().stream()
            .flatMap(List::stream)
            .filter(ParkingSlot::isAvailable)
            .collect(Collectors.toList());
    }
    
    private Optional<ParkingSlot> findSlotByAddress(SlotAddress address) {
        return floorSlots.getOrDefault(address.getFloor(), Collections.emptyList())
            .stream()
            .filter(slot -> slot.getAddress().equals(address))
            .findFirst();
    }
    
    private void notifyObservers(Consumer<ParkingEventObserver> action) {
        observers.forEach(action);
    }
    
    // Management methods
    public int getTotalSlots() {
        return floorSlots.values().stream().mapToInt(List::size).sum();
    }
    
    public int getAvailableSlots() {
        return getAllAvailableSlots().size();
    }
    
    public int getOccupiedSlots() {
        return getTotalSlots() - getAvailableSlots();
    }
}