package dev.dmzhideout.block;

import dev.dmzhideout.zone.SafeZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/** Marker block; server SavedData is the authoritative source of protection. */
public final class HideoutCoreBlock extends Block {
    public HideoutCoreBlock(Properties properties) { super(properties); }

    @Override
    public void onRemove(BlockState oldState, Level level, BlockPos pos,
                         BlockState newState, boolean isMoving) {
        if (oldState.getBlock() != newState.getBlock() &&
                level instanceof ServerLevel server) {
            SafeZoneSavedData.of(server).unregister(server, pos);
        }
        super.onRemove(oldState, level, pos, newState, isMoving);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }
}
