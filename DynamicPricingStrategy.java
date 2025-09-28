import java.time.LocalDateTime;
import java.util.Objects;

public class DynamicPricingStrategy implements PricingStrategy {
    private final double surgeMultiplier;
    private final PricingStrategy baseStrategy;
    
    public DynamicPricingStrategy(double surgeMultiplier, PricingStrategy baseStrategy) {
        this.surgeMultiplier = Math.max(1.0, surgeMultiplier);
        this.baseStrategy = Objects.requireNonNull(baseStrategy);
    }
    
    @Override
    public double calculateFee(ParkingTicket ticket, LocalDateTime exitTime) {
        double baseFee = baseStrategy.calculateFee(ticket, exitTime);
        return Math.round(baseFee * surgeMultiplier * 100.0) / 100.0;
    }
    
    @Override
    public String getStrategyName() {
        return baseStrategy.getStrategyName() + " (Surge x" + surgeMultiplier + ")";
    }
}