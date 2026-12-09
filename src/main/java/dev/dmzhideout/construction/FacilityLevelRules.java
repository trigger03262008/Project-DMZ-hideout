package dev.dmzhideout.construction;

/** Pure level rules. Core and Stash retain their own existing storage and upgrade rules. */
public final class FacilityLevelRules {
    public static final int INITIAL = 1, MAX = 3;
    private FacilityLevelRules() {}

    public static boolean managedLevel(String path) {
        return "med_station".equals(path) || "trading_center".equals(path) || "salvage_workbench".equals(path);
    }

    public static int normalize(int level) {
        return level>=INITIAL && level<=MAX ? level : INITIAL;
    }

    public static boolean canAdvance(int current,int expected,int next,int coreTier) {
        return current>=INITIAL && current<MAX && current==expected
                && next==current+1 && coreTier>=next;
    }
}
