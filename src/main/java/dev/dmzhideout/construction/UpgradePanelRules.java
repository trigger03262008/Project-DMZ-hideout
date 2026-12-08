package dev.dmzhideout.construction;

/** GUI reason priority and stale confirmation checks. */
public final class UpgradePanelRules {
    public static final int LOADING=0, READY=1, OFFLINE=2, MAX=3, CORE=4, MATERIALS=5;
    private UpgradePanelRules() {}
    public static int reason(int tier,int max,boolean active,int core,int iron,int extra,int needIron,int needExtra,boolean creative) {
        if(tier<1 || max<1) return LOADING;
        if(tier>=max) return MAX;
        if(!active) return OFFLINE;
        if(core<tier+1) return CORE;
        return !creative && (iron<needIron || extra<needExtra) ? MATERIALS : READY;
    }
    public static boolean accepts(int reason,int actualTier,int expectedTier) {
        return reason==READY && actualTier>=1 && actualTier<3 && actualTier==expectedTier;
    }
}
