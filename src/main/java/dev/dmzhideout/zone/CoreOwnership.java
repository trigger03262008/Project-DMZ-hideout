package dev.dmzhideout.zone;

import java.util.Objects;
import java.util.UUID;

/** Ownership rules independent of Minecraft and scoreboard implementation. */
public final class CoreOwnership {
    private CoreOwnership() { }

    public static String personalKey(UUID uuid) { return "player:" + uuid; }

    public static boolean owns(String personal, String current, String claim) {
        return claim != null && (claim.equals(personal) || claim.equals(current));
    }

    /** Sharing is one-way, never replaces an existing team claim. */
    public static boolean canShare(String personal, String team, String source,
                                   boolean teamHasCore, boolean pending) {
        return personal != null && personal.startsWith("player:") &&
                Objects.equals(personal, source) && team != null && team.startsWith("team:") &&
                team.length() > 5 && !teamHasCore && !pending;
    }
}
