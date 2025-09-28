enum SlotFeature {
    EV_CHARGING(5.0);
    
    private final double additionalRate;
    
    SlotFeature(double additionalRate) {
        this.additionalRate = additionalRate;
    }
    
    public double getAdditionalRate() { return additionalRate; }
}