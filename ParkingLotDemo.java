import java.util.Optional;

public class ParkingLotDemo {
    public static void main(String[] args) {
        // Build parking lot with multiple floors
        ParkingLotSystem parkingLot = new ParkingLotSystem.Builder()
            .addFloor(0)
            .addFloor(1)
            .addFloor(2)
            // Ground floor - mixed slots
            .addSlot(0, new SlotAddress(0, "A1"), SlotType.CAR)
            .addSlot(0, new SlotAddress(0, "A2"), SlotType.CAR, SlotFeature.EV_CHARGING)
            .addSlot(0, new SlotAddress(0, "B1"), SlotType.LARGE)
            .addSlot(0, new SlotAddress(0, "B2"), SlotType.LARGE, SlotFeature.EV_CHARGING)
            // Floor 1 - more slots
            .addSlot(1, new SlotAddress(1, "C1"), SlotType.MOTORCYCLE)
            .addSlot(1, new SlotAddress(1, "C2"), SlotType.CAR)
            .addSlot(1, new SlotAddress(1, "D1"), SlotType.LARGE, SlotFeature.EV_CHARGING)
            // Add observers
            .addObserver(new MetricsObserver())
            .withPricingStrategy(new StandardPricingStrategy())
            .withAllocationStrategy(new NearestSlotStrategy())
            .build();
        
        System.out.println("=== Parking Lot System Demo ===");
        System.out.println("Total slots: " + parkingLot.getTotalSlots());
        System.out.println("Available slots: " + parkingLot.getAvailableSlots());
        
        // Test parking vehicles
        Vehicle car1 = new Vehicle("ABC-123", VehicleType.CAR, false);
        Vehicle evCar = new Vehicle("EV-456", VehicleType.CAR, true);
        Vehicle motorcycle = new Vehicle("BIKE-789", VehicleType.MOTORCYCLE, false);
        
        // Park vehicles
        Optional<ParkingTicket> ticket1 = parkingLot.parkVehicle(car1, "Gate-A");
        Optional<ParkingTicket> ticket2 = parkingLot.parkVehicle(evCar, "Gate-B");
        Optional<ParkingTicket> ticket3 = parkingLot.parkVehicle(motorcycle, "Gate-A");
        
        ticket1.ifPresent(t -> System.out.println("\n" + t));
        ticket2.ifPresent(t -> System.out.println("\n" + t));
        ticket3.ifPresent(t -> System.out.println("\n" + t));
        
        System.out.println("\nOccupied slots: " + parkingLot.getOccupiedSlots());
        System.out.println("Available slots: " + parkingLot.getAvailableSlots());
        
        // Test exit and payment
        if (ticket1.isPresent()) {
            try {
                Thread.sleep(2000); // Simulate parking time
                Optional<Double> fee = parkingLot.exitVehicle(ticket1.get().getTicketId());
                fee.ifPresent(f -> System.out.println("\nFee for " + car1.getVehicleNumber() + ": $" + f));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // Test dynamic pricing
        System.out.println("\n=== Testing Dynamic Pricing ===");
        parkingLot.setPricingStrategy(new DynamicPricingStrategy(1.5, new StandardPricingStrategy()));
        
        if (ticket2.isPresent()) {
            Optional<Double> fee = parkingLot.exitVehicle(ticket2.get().getTicketId());
            fee.ifPresent(f -> System.out.println("Fee with surge pricing: $" + f));
        }
        
        System.out.println("\nFinal available slots: " + parkingLot.getAvailableSlots());
    }
}