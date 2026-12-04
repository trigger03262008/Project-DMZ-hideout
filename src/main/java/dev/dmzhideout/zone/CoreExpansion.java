package dev.dmzhideout.zone;

/** Saved dimensions are independent of later server configuration changes. */
public record CoreExpansion(int tier, int horizontal, int vertical) {
    public static final int MAX_TIER = 5, MAX_RADIUS = 128;
    public CoreExpansion {
        if (tier < 1 || tier > MAX_TIER || horizontal < 3 || horizontal > MAX_RADIUS ||
                vertical < 3 || vertical > MAX_RADIUS) throw new IllegalArgumentException("Invalid core dimensions");
    }
    public CoreExpansion next(int horizontalStep, int verticalStep) {
        if (tier >= MAX_TIER || horizontalStep < 1 || verticalStep < 1) return null;
        int h = Math.min(MAX_RADIUS, horizontal + horizontalStep);
        int v = Math.min(MAX_RADIUS, vertical + verticalStep);
        return h == horizontal && v == vertical ? null : new CoreExpansion(tier + 1, h, v);
    }
    public int cost(int baseCost) { return Math.multiplyExact(tier, baseCost); }
}
