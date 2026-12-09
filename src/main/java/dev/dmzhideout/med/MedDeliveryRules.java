package dev.dmzhideout.med;

/** Validate both the measured stock delta and the mutable intake remainder. */
public final class MedDeliveryRules {
    private MedDeliveryRules(){}
    public static int remaining(int requested,int actual,int reportedRemaining){
        if(requested<=0 || actual<0 || actual>requested || reportedRemaining<0
                || reportedRemaining!=requested-actual)return -1;
        return reportedRemaining;
    }
}
