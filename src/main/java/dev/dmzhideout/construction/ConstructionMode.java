package dev.dmzhideout.construction;

/** Server placement policy; external command/world edits may not emit placement events. */
public final class ConstructionMode {
    public enum Decision { LEGACY, VALIDATE, DENY }
    private ConstructionMode() {}
    public static Decision placement(boolean strict,boolean actualPlayer,boolean hammerOffhand) {
        if(actualPlayer && hammerOffhand) return Decision.VALIDATE;
        return strict ? Decision.DENY : Decision.LEGACY;
    }
}
