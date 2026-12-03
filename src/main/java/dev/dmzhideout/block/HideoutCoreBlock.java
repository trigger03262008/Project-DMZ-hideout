package dev.dmzhideout.block;

import dev.dmzhideout.zone.SafeZoneSavedData;
import dev.dmzhideout.zone.SafeZoneEvents;
import dev.dmzhideout.config.HideoutConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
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
            SafeZoneEvents.invalidateCorePlacement(server, pos);
            SafeZoneSavedData.of(server).unregister(server, pos);
        }
        super.onRemove(oldState, level, pos, newState, isMoving);
    }

    /** Empty-hand interaction reads the exact core, not a nearby zone. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty())
            return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer viewer))
            return InteractionResult.PASS;
        SafeZoneSavedData data = SafeZoneSavedData.of(server);
        var zone = data.coreAt(server, pos);
        if (zone == null) {
            viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.status_inactive"), true);
        } else if (data.isOwner(viewer, zone)) {
            viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.status_owned",
                    HideoutConfig.horizontal(), HideoutConfig.vertical()), true);
        } else {
            viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.status_foreign"), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }
}
