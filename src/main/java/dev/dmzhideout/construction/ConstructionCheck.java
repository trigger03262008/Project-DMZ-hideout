package dev.dmzhideout.construction;

import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.zone.SafeZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Read-only validation shared by the hammer preview and server-side placement event. */
public final class ConstructionCheck {
    public enum Result { READY, FORMED, DENIED, UNLOADED, FOUNDATION, OCCUPIED, BLUEPRINT, TIER }
    private ConstructionCheck() {}

    public static boolean isFacility(BlockState state) {
        return state.is(HideoutBlocks.STASH.get()) || state.is(HideoutBlocks.MED_STATION.get())
                || state.is(HideoutBlocks.TRADING_CENTER.get()) || state.is(HideoutBlocks.SALVAGE_WORKBENCH.get());
    }

    public static Result inspect(ServerLevel level, ServerPlayer player, BlockPos target, Block facility) {
        var blueprint = ConstructionBlueprints.forFacility(facility);
        Result access = checkAccess(level,player,target,blueprint);
        if (access != Result.READY) return access;
        for (var cell : blueprint.cells()) {
            BlockState state = level.getBlockState(target.offset(cell.offset()));
            if (!state.is(cell.block())) return Result.FOUNDATION;
        }
        BlockState state = level.getBlockState(target);
        if (state.is(facility)) return Result.FORMED;
        return state.isAir() ? Result.READY : Result.OCCUPIED;
    }

    /** Validate all reads before exposing any footprint status. */
    static Result checkAccess(ServerLevel level, ServerPlayer player, BlockPos target,
                              ConstructionBlueprints.Blueprint blueprint) {
        if (player.serverLevel()!=level || !player.isAlive() || player.isSpectator()
                || player instanceof net.minecraftforge.common.util.FakePlayer)
            return Result.DENIED;
        if (level.isOutsideBuildHeight(target) || !level.getWorldBorder().isWithinBounds(target))
            return Result.DENIED;
        if (!level.hasChunkAt(target)) return Result.UNLOADED;
        SafeZoneSavedData data = SafeZoneSavedData.of(level);
        var zone = data.at(level, target);
        if (!data.isOwner(player, zone)) return Result.DENIED;
        if (!level.hasChunkAt(zone.center())) return Result.UNLOADED;
        if (!level.getBlockState(zone.center()).is(HideoutBlocks.HIDEOUT_CORE.get()))
            return Result.DENIED;
        if (blueprint == null) return Result.BLUEPRINT;
        if (zone.size().tier() < blueprint.minimumCoreTier()) return Result.TIER;
        // Validate the whole footprint before reading its blocks, without forcing chunks.
        for (var cell : blueprint.cells()) {
            BlockPos p = target.offset(cell.offset());
            if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p))
                return Result.DENIED;
            if (!level.hasChunkAt(p)) return Result.UNLOADED;
            if (!zone.equals(data.at(level, p))) return Result.DENIED;
        }
        return Result.READY;
    }
}
