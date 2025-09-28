public class MetricsObserver implements ParkingEventObserver {
    @Override
    public void onVehicleParked(ParkingTicket ticket) {
        System.out.println("[METRICS] Vehicle parked: " + ticket.getVehicle().getVehicleNumber());
    }
    
    @Override
    public void onVehicleExited(ParkingTicket ticket, double fee) {
        System.out.println("[METRICS] Vehicle exited, fee collected: $" + fee);
    }
    
    @Override
    public void onParkingFull() {
        System.out.println("[METRICS] Parking lot is now full");
    }
    
    @Override
    public void onParkingAvailable() {
        System.out.println("[METRICS] Parking lot has available slots");
    }
}