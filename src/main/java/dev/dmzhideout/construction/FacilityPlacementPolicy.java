package dev.dmzhideout.construction;

/** Pure decisions for Forge snapshot transitions and pending enrollment. */
public final class FacilityPlacementPolicy {
    public enum Removal { IGNORE_RESTORE, DEFER_CAPTURE, REMOVE_NOW }
    private FacilityPlacementPolicy() {}

    public static Removal removal(boolean restoring, boolean capturing) {
        if(restoring) return Removal.IGNORE_RESTORE;
        return capturing ? Removal.DEFER_CAPTURE : Removal.REMOVE_NOW;
    }

    public static boolean commit(boolean canceled,boolean loaded,boolean matches) {
        return !canceled && loaded && matches;
    }

    public static boolean clearCapturedRecord(boolean loaded,boolean sameBlock) {
        return loaded && !sameBlock;
    }
}
