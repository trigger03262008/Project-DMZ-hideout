package dev.dmzhideout.construction;

/** Pure service-level policy; neither prices nor Loot output amounts are changed. */
public final class FacilityServiceLevels {
    private FacilityServiceLevels() {}
    public static int basketLimit(int tier) {
        return switch(tier) { case 1 -> 6; case 2 -> 12; case 3 -> 24; default -> 0; };
    }
    public static boolean allowsBasket(int tier,int lines) {
        return lines>0 && lines<=basketLimit(tier);
    }
    public static int requiredRepairTier(int toolTier) {
        return switch(toolTier) { case 0,1 -> 2; case 2 -> 3; default -> 4; };
    }
    public static boolean allowsRepair(int station,int toolTier) {
        return station>=1 && station<=3 && station>=requiredRepairTier(toolTier);
    }
}
