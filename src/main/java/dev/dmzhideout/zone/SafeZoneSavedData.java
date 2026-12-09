package dev.dmzhideout.zone;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import dev.dmzhideout.config.HideoutConfig;

/**
 * One *active* core per team (or solo player) across all dimensions in a world.
 * Old physical cores are inert after relocation. The zone is not stored on a
 * movable item or player entity; owners survive logout and death.
 */
public final class SafeZoneSavedData extends SavedData {
    public record Zone(String ownerKey, String dimension, BlockPos center, CoreExpansion size) {
        public Zone(String ownerKey, String dimension, BlockPos center) {
            this(ownerKey, dimension, center, defaultSize());
        }
    }

    private static CoreExpansion defaultSize() {
        return new CoreExpansion(1, HideoutConfig.horizontal(), HideoutConfig.vertical());
    }

    public CoreExpansion sizeFor(String owner) {
        Zone current = zones.get(owner);
        return current == null ? defaultSize() : current.size();
    }
    private final Map<String, Zone> zones = new HashMap<>();

    private SafeZoneSavedData() { }

    public static SafeZoneSavedData of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                SafeZoneSavedData::load, SafeZoneSavedData::new, "dmzhideout_safezones");
    }

    /** The scoreboard team is our temporary party provider; solo uses the UUID. */
    public static String ownerKey(ServerPlayer player) {
        return player.getTeam() == null ? personalKey(player)
                : "team:" + player.getTeam().getName();
    }

    public static String personalKey(ServerPlayer player) {
        return CoreOwnership.personalKey(player.getUUID());
    }

    public Zone personalCore(ServerPlayer player) {
        return zones.get(personalKey(player));
    }

    /** Transfer the exact personal claim to the current team, without touching its size. */
    public boolean sharePersonalCore(ServerPlayer player, Zone expected) {
        String personal = personalKey(player), team = ownerKey(player);
        Zone current = zones.get(personal);
        if (current == null || !current.equals(expected)
                || !CoreOwnership.canShare(personal, team, current.ownerKey(),
                        zones.containsKey(team), SafeZoneEvents.hasPendingOwner(player.serverLevel(), personal)
                        || SafeZoneEvents.hasPendingOwner(player.serverLevel(), team))) return false;
        if (!current.dimension().equals(player.serverLevel().dimension().location().toString())
                || !player.serverLevel().hasChunkAt(current.center())
                || !player.serverLevel().getBlockState(current.center())
                    .is(dev.dmzhideout.block.HideoutBlocks.HIDEOUT_CORE.get())
                || player.isSpectator()
                || player.distanceToSqr(current.center().getX()+0.5,
                    current.center().getY()+0.5, current.center().getZ()+0.5) > 64) return false;
        // Preserve coordinates, tier, dimensions and all independent facility NBT.
        zones.remove(personal);
        zones.put(team, new Zone(team, current.dimension(), current.center(), current.size()));
        setDirty();
        return true;
    }

    public static SafeZoneSavedData load(CompoundTag root) {
        SafeZoneSavedData result = new SafeZoneSavedData();
        for (Tag raw : root.getList("Zones", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) raw;
            String owner = tag.getString("Owner");
            String dimension = tag.getString("Dimension");
            if (owner.length() < 5 || owner.length() > 160 ||
                    ResourceLocation.tryParse(dimension) == null) continue;
            BlockPos pos = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
            CoreExpansion size = defaultSize();
            if (tag.contains("CoreTier", Tag.TAG_INT) && tag.contains("HorizontalRadius", Tag.TAG_INT)
                    && tag.contains("VerticalRadius", Tag.TAG_INT)) {
                try {
                    size = new CoreExpansion(tag.getInt("CoreTier"), tag.getInt("HorizontalRadius"),
                            tag.getInt("VerticalRadius"));
                } catch (IllegalArgumentException invalid) {
                    // Preserve the claim at base size if its expansion fields are malformed.
                }
            }
            result.zones.put(owner, new Zone(owner, dimension, pos, size));
        }
        result.setDirty(); // Persist migrated legacy dimensions.
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag root) {
        ListTag list = new ListTag();
        zones.values().forEach(zone -> {
            CompoundTag z = new CompoundTag();
            z.putString("Owner", zone.ownerKey());
            z.putString("Dimension", zone.dimension());
            z.putInt("X", zone.center().getX());
            z.putInt("Y", zone.center().getY());
            z.putInt("Z", zone.center().getZ());
            z.putInt("CoreTier", zone.size().tier());
            z.putInt("HorizontalRadius", zone.size().horizontal());
            z.putInt("VerticalRadius", zone.size().vertical());
            list.add(z);
        });
        root.put("Zones", list);
        return root;
    }

    /** Current authoritative active zones; old relocated cores have no entry. */
    public List<Zone> activeZones() {
        return List.copyOf(zones.values());
    }

    public Zone at(ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().location().toString();
        for (Zone zone : zones.values()) {
            if (zone.dimension().equals(dimension) &&
                    ZoneGeometry.contains(zone.center().getX(), zone.center().getY(),
                            zone.center().getZ(), pos.getX(), pos.getY(), pos.getZ(),
                            zone.size().horizontal(), zone.size().vertical())) return zone;
        }
        return null;
    }

    /** Exact active core lookup; an inert core inside a protected area is not active. */
    public Zone coreAt(ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().location().toString();
        for (Zone zone : zones.values()) {
            if (zone.dimension().equals(dimension) && zone.center().equals(pos)) return zone;
        }
        return null;
    }

    public boolean canClaim(ServerLevel level, BlockPos pos, String newOwner) {
        return canClaim(level, pos, newOwner, sizeFor(newOwner));
    }

    public boolean canClaim(ServerLevel level, BlockPos pos, String newOwner, CoreExpansion proposed) {
        String dimension = level.dimension().location().toString();
        for (Zone zone : zones.values()) {
            if (ZoneGeometry.claimConflict(zone.ownerKey(), zone.dimension(),
                    zone.center().getX(), zone.center().getY(), zone.center().getZ(),
                    newOwner, dimension, pos.getX(), pos.getY(), pos.getZ(),
                    zone.size().horizontal(), zone.size().vertical(),
                    proposed.horizontal(), proposed.vertical())) return false;
        }
        return true;
    }

    /** Caller must have validated no foreign-zone overlap on server thread. */
    public void claim(ServerLevel level, BlockPos pos, String owner) {
        zones.put(owner, new Zone(owner, level.dimension().location().toString(),
                pos.immutable(), sizeFor(owner)));
        setDirty();
    }

    public boolean expand(ServerLevel level, BlockPos pos, String owner, CoreExpansion expected,
                          CoreExpansion next) {
        Zone current = zones.get(owner);
        if (current == null || !current.dimension().equals(level.dimension().location().toString())
                || !current.center().equals(pos) || !current.size().equals(expected)
                || next.tier() != expected.tier() + 1
                || next.horizontal() < expected.horizontal() || next.vertical() < expected.vertical()
                || !canClaim(level, pos, owner, next)) return false;
        zones.put(owner, new Zone(owner, current.dimension(), current.center(), next));
        setDirty();
        return true;
    }

    /** Only unregister the currently ACTIVE core, not a deactivated old one. */
    public void unregister(ServerLevel level, BlockPos pos) {
        String dimension = level.dimension().location().toString();
        if (zones.values().removeIf(zone -> zone.dimension().equals(dimension)
                && zone.center().equals(pos))) setDirty();
    }

    public boolean isOwner(ServerPlayer player, Zone zone) {
        return zone != null && CoreOwnership.owns(personalKey(player), ownerKey(player), zone.ownerKey());
    }

    public Zone activeCore(ServerPlayer player) {
        return zones.get(ownerKey(player));
    }
}
