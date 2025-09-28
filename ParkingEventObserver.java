public interface ParkingEventObserver {
    void onVehicleParked(ParkingTicket ticket);
    void onVehicleExited(ParkingTicket ticket, double fee);
    void onParkingFull();
    void onParkingAvailable();
}