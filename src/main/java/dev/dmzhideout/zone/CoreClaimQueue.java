package dev.dmzhideout.zone;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Server-thread reservation queue, independent of Minecraft for regression tests. */
public final class CoreClaimQueue<T> {
    public record Entry<T>(String owner, String dimension, int x, int y, int z,
                           BooleanSupplier cancelled, T payload, int horizontal, int vertical) { }
    private final List<Entry<T>> pending = new ArrayList<>();

    public void add(String owner, String dimension, int x, int y, int z,
                    BooleanSupplier cancelled, T payload) {
        add(owner, dimension, x, y, z, cancelled, payload, -1, -1);
    }

    public void add(String owner, String dimension, int x, int y, int z,
                    BooleanSupplier cancelled, T payload, int horizontal, int vertical) {
        pending.add(new Entry<>(Objects.requireNonNull(owner), Objects.requireNonNull(dimension),
                x, y, z, Objects.requireNonNull(cancelled), Objects.requireNonNull(payload), horizontal, vertical));
    }

    public boolean conflicts(String owner, String dimension, int x, int y, int z,
                             int horizontalRadius, int verticalRadius) {
        for (Entry<T> entry : pending) {
            if (!entry.cancelled().getAsBoolean() &&
                    ZoneGeometry.claimConflict(entry.owner(), entry.dimension(),
                            entry.x(), entry.y(), entry.z(), owner, dimension,
                            x, y, z, entry.horizontal() < 0 ? horizontalRadius : entry.horizontal(),
                            entry.vertical() < 0 ? verticalRadius : entry.vertical(),
                            horizontalRadius, verticalRadius)) return true;
        }
        return false;
    }

    public boolean hasOwner(String owner) {
        return pending.stream().anyMatch(e -> e.owner().equals(owner) && !e.cancelled().getAsBoolean());
    }

    /** A removed physical core cannot authorize a later replacement at that position. */
    public void invalidate(String dimension, int x, int y, int z) {
        pending.removeIf(entry -> entry.dimension().equals(dimension) &&
                entry.x() == x && entry.y() == y && entry.z() == z);
    }

    /** Preserve event order (including successive same-owner relocations). */
    public List<Entry<T>> drainAccepted() {
        List<Entry<T>> accepted = pending.stream()
                .filter(entry -> !entry.cancelled().getAsBoolean()).toList();
        pending.clear();
        return accepted;
    }
}
