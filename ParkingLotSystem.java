import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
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
    private final AtomicInteger freeSlots;
    private volatile PricingStrategy pricingStrategy;
    private volatile SlotAllocationStrategy allocationStrategy;
    
    public ParkingLotSystem() {
        this(new HashMap<>(), Collections.emptyList(),
             new StandardPricingStrategy(), new NearestSlotStrategy());
    }
    
    // Copies the inputs into unmodifiable lists so nothing outside can mutate what other threads iterate
    private ParkingLotSystem(Map<Integer, List<ParkingSlot>> floors, List<ParkingEventObserver> observers,
                             PricingStrategy pricing, SlotAllocationStrategy allocation) {
        this.floorSlots = new ConcurrentHashMap<>();
        floors.forEach((floor, slots) ->
            floorSlots.put(floor, Collections.unmodifiableList(new ArrayList<>(slots))));
        this.observers = Collections.unmodifiableList(new ArrayList<>(observers));
        this.activeTickets = new ConcurrentHashMap<>();
        this.ticketCounter = new AtomicLong(1);
        this.freeSlots = new AtomicInteger(
            (int) floorSlots.values().stream().flatMap(List::stream).filter(ParkingSlot::isAvailable).count());
        this.pricingStrategy = pricing;
        this.allocationStrategy = allocation;
    }
    
    // Builder pattern for initialization. One-shot: build() may be called once, and the builder is dead afterwards.
    public static class Builder {
        private final Map<Integer, List<ParkingSlot>> floors = new HashMap<>();
        private final List<ParkingEventObserver> observers = new ArrayList<>();
        private PricingStrategy pricingStrategy = new StandardPricingStrategy();
        private SlotAllocationStrategy allocationStrategy = new NearestSlotStrategy();
        private boolean built = false;
        
        private void ensureNotBuilt() {
            if (built) {
                throw new IllegalStateException("Builder already used; build() is one-shot");
            }
        }
        
        public Builder addFloor(int floorNumber) {
            ensureNotBuilt();
            floors.put(floorNumber, new ArrayList<>());
            return this;
        }
        
        public Builder addSlot(int floor, SlotAddress address, SlotType type, SlotFeature... features) {
            ensureNotBuilt();
            ParkingSlot slot = ParkingSlotFactory.createSlot(address, type, features);
            floors.computeIfAbsent(floor, k -> new ArrayList<>()).add(slot);
            return this;
        }
        
        public Builder withPricingStrategy(PricingStrategy strategy) {
            ensureNotBuilt();
            this.pricingStrategy = strategy;
            return this;
        }
        
        public Builder withAllocationStrategy(SlotAllocationStrategy strategy) {
            ensureNotBuilt();
            this.allocationStrategy = strategy;
            return this;
        }
        
        public Builder addObserver(ParkingEventObserver observer) {
            ensureNotBuilt();
            observers.add(observer);
            return this;
        }
        
        public ParkingLotSystem build() {
            ensureNotBuilt();
            built = true;
            return new ParkingLotSystem(floors, observers, pricingStrategy, allocationStrategy);
        }
    }
    
    public Optional<ParkingTicket> parkVehicle(Vehicle vehicle, String entryGate) {
        Objects.requireNonNull(vehicle);
        Objects.requireNonNull(entryGate);
        List<ParkingSlot> candidates = getAllAvailableSlots();
        
        if (candidates.isEmpty()) {
            notifyObservers(observer -> observer.onParkingFull());
            return Optional.empty();
        }
        
        // Pick a candidate, claim it with CAS; if another thread won it, retry with the next candidate.
        // Bounded by the initial candidate count so a misbehaving strategy cannot spin forever.
        ParkingSlot slot = null;
        boolean lostRace = false;
        for (int attempts = candidates.size(); attempts > 0 && slot == null; attempts--) {
            Optional<ParkingSlot> selectedSlot = allocationStrategy.findSlot(candidates, vehicle);
            if (selectedSlot.isEmpty()) {
                if (lostRace) {
                    notifyObservers(observer -> observer.onParkingFull());
                }
                return Optional.empty();
            }
            if (selectedSlot.get().tryOccupy(vehicle)) {
                slot = selectedSlot.get();
            } else {
                lostRace = true;
                candidates = new ArrayList<>(candidates);
                candidates.remove(selectedSlot.get());
            }
        }
        
        if (slot == null) {
            notifyObservers(observer -> observer.onParkingFull());
            return Optional.empty();
        }
        freeSlots.decrementAndGet();
        
        // No ticket without a won CAS. If anything after the CAS throws, undo both the slot and the ticket.
        String ticketId = null;
        try {
            ticketId = "TKT" + String.format("%06d", ticketCounter.getAndIncrement());
            ParkingTicket ticket = new ParkingTicket(
                ticketId, vehicle, slot.getAddress(), LocalDateTime.now(), entryGate
            );
            activeTickets.put(ticketId, ticket);
            notifyObservers(observer -> observer.onVehicleParked(ticket));
            return Optional.of(ticket);
        } catch (RuntimeException | Error e) {
            if (ticketId != null) {
                activeTickets.remove(ticketId);
            }
            slot.release();
            freeSlots.incrementAndGet();
            throw e;
        }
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
        // Fire only on the 0 -> 1 transition; the atomic counter makes this race-free
        boolean wasFull = freeSlots.incrementAndGet() == 1;
        LocalDateTime exitTime = LocalDateTime.now();
        double fee = pricingStrategy.calculateFee(ticket, exitTime);
        
        notifyObservers(observer -> observer.onVehicleExited(ticket, fee));
        if (wasFull) {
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