package dev.dmzhideout.construction;

/** Pure rules: stored marker means enrolled; current conditions decide availability. */
public final class FacilityLifecycle {
    public enum Status { LEGACY, ACTIVE, OFFLINE, UNLOADED, UNREGISTERED, PENDING }
    private FacilityLifecycle() {}

    public static Status status(boolean loaded, boolean enrolled, boolean valid) {
        return status(loaded,enrolled,valid,false);
    }

    public static Status status(boolean loaded,boolean enrolled,boolean valid,boolean requireRegistration) {
        if (!loaded) return Status.UNLOADED;
        if (!enrolled) return requireRegistration ? Status.UNREGISTERED : Status.LEGACY;
        return valid ? Status.ACTIVE : Status.OFFLINE;
    }

    public static boolean allowsOperation(Status status) {
        return status == Status.LEGACY || status == Status.ACTIVE;
    }
}
