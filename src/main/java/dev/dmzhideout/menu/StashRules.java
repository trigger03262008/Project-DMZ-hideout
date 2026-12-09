package dev.dmzhideout.menu;

/** Pure bounded storage and progression rules. */
public final class StashRules {
    private StashRules() { }
    public static int upgradeCost(int tier, int maxTier, int base) {
        if (tier < 1 || tier >= maxTier || base <= 0) return 0;
        return Math.multiplyExact(tier, base);
    }
    public static boolean writable(int index, int capacity, boolean locked, boolean access) {
        return access && index >= 0 && index < capacity && !locked;
    }
    public static boolean canUpgrade(boolean owner, boolean spectator, boolean creative, int cost, int iron) {
        return owner && !spectator && cost > 0 && (creative || iron >= cost);
    }
}
