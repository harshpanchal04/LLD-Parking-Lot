import java.time.LocalDateTime;

public interface PricingStrategy {
    double calculateFee(ParkingTicket ticket, LocalDateTime exitTime);
    String getStrategyName();
}