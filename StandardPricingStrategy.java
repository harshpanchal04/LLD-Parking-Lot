import java.time.*;

public class StandardPricingStrategy implements PricingStrategy {
    @Override
    public double calculateFee(ParkingTicket ticket, LocalDateTime exitTime) {
        Duration duration = Duration.between(ticket.getEntryTime(), exitTime);
        long hours = Math.max(1, duration.toHours()); // Minimum 1 hour
        
        // Get slot to determine rates
        // In real implementation, you'd get this from parking lot system
        double baseRate = 5.0; // This would come from slot type
        double total = hours * baseRate;
        
        return Math.round(total * 100.0) / 100.0; // Round to 2 decimal places
    }
    
    @Override
    public String getStrategyName() {
        return "Standard Pricing";
    }
}