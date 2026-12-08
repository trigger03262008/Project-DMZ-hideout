package dev.dmzhideout.construction;

import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.zone.SafeZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Read-only validation shared by the hammer preview and server-side placement event. */
public final class ConstructionCheck {
    public enum Result { READY, FORMED, DENIED, UNLOADED, FOUNDATION, OCCUPIED }
    private ConstructionCheck() {}

    public static boolean isFacility(BlockState state) {
        return state.is(HideoutBlocks.STASH.get()) || state.is(HideoutBlocks.MED_STATION.get())
                || state.is(HideoutBlocks.TRADING_CENTER.get()) || state.is(HideoutBlocks.SALVAGE_WORKBENCH.get());
    }

    public static Result inspect(ServerLevel level, ServerPlayer player, BlockPos target) {
        if (player.isSpectator() || player instanceof net.minecraftforge.common.util.FakePlayer)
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
        // Validate the whole footprint before reading its blocks, without forcing chunks.
        for (var cell : ConstructionLayout.FOUNDATION) {
            BlockPos p = target.offset(cell.x(), cell.y(), cell.z());
            if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p))
                return Result.DENIED;
            if (!level.hasChunkAt(p)) return Result.UNLOADED;
            if (!zone.equals(data.at(level, p))) return Result.DENIED;
        }
        for (var cell : ConstructionLayout.FOUNDATION) {
            BlockState state = level.getBlockState(target.offset(cell.x(), cell.y(), cell.z()));
            if (!state.is(cell.center() ? Blocks.IRON_BLOCK : Blocks.STONE_BRICKS))
                return Result.FOUNDATION;
        }
        BlockState state = level.getBlockState(target);
        if (isFacility(state)) return Result.FORMED;
        return state.isAir() ? Result.READY : Result.OCCUPIED;
    }
}
