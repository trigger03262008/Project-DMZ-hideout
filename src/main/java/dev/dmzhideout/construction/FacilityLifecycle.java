package dev.dmzhideout.construction;

/** Pure rules: stored marker means enrolled; current conditions decide availability. */
public final class FacilityLifecycle {
    public enum Status { LEGACY, ACTIVE, OFFLINE, UNLOADED }
    private FacilityLifecycle() {}

    public static Status status(boolean loaded, boolean enrolled, boolean valid) {
        if (!loaded) return Status.UNLOADED;
        if (!enrolled) return Status.LEGACY;
        return valid ? Status.ACTIVE : Status.OFFLINE;
    }

    public static boolean allowsOperation(Status status) {
        return status == Status.LEGACY || status == Status.ACTIVE;
    }
}
