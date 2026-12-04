package dev.dmzhideout.block;

import dev.dmzhideout.zone.SafeZoneSavedData;
import dev.dmzhideout.zone.SafeZoneEvents;
import dev.dmzhideout.config.HideoutConfig;
import dev.dmzhideout.zone.CoreExpansion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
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
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean upgrade = held.is(Items.IRON_INGOT) && !player.isShiftKeyDown();
        if (!held.isEmpty() && !upgrade) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer viewer))
            return InteractionResult.PASS;
        SafeZoneSavedData data = SafeZoneSavedData.of(server);
        var zone = data.coreAt(server, pos);
        if (upgrade) {
            if (zone == null || !data.isOwner(viewer, zone) || viewer.isSpectator()) {
                viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.upgrade_denied"), true);
                return InteractionResult.CONSUME;
            }
            CoreExpansion current = zone.size();
            CoreExpansion next = current.next(HideoutConfig.EXPANSION_HORIZONTAL_STEP.get(),
                    HideoutConfig.EXPANSION_VERTICAL_STEP.get());
            int baseCost = HideoutConfig.EXPANSION_IRON_COST.get();
            if (next == null || baseCost == 0) {
                viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.upgrade_unavailable"), true);
                return InteractionResult.CONSUME;
            }
            int cost = current.cost(baseCost);
            int available = 0;
            for (ItemStack stack : viewer.getInventory().items)
                if (stack.is(Items.IRON_INGOT)) available += stack.getCount();
            if (!viewer.getAbilities().instabuild && available < cost) {
                viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.upgrade_cost", cost), true);
                return InteractionResult.CONSUME;
            }
            String owner = zone.ownerKey();
            if (!SafeZoneEvents.canExpandPending(server, pos, owner, next)
                    || !data.expand(server, pos, owner, current, next)) {
                viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.upgrade_conflict"), true);
                return InteractionResult.CONSUME;
            }
            if (!viewer.getAbilities().instabuild) {
                int remaining = cost;
                for (ItemStack stack : viewer.getInventory().items) {
                    if (!stack.is(Items.IRON_INGOT)) continue;
                    int take = Math.min(remaining, stack.getCount());
                    stack.shrink(take);
                    remaining -= take;
                    if (remaining == 0) break;
                }
                viewer.getInventory().setChanged();
            }
            viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.upgraded",
                    next.tier(), next.horizontal(), next.vertical()), true);
            return InteractionResult.CONSUME;
        }
        if (zone == null) {
            viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.status_inactive"), true);
        } else if (data.isOwner(viewer, zone)) {
            viewer.displayClientMessage(Component.translatable("message.dmzhideout.core.status_owned",
                    zone.size().tier(), zone.size().horizontal(), zone.size().vertical()), true);
            CoreExpansion next = zone.size().next(HideoutConfig.EXPANSION_HORIZONTAL_STEP.get(),
                    HideoutConfig.EXPANSION_VERTICAL_STEP.get());
            if (next != null && HideoutConfig.EXPANSION_IRON_COST.get() > 0)
                viewer.sendSystemMessage(Component.translatable("message.dmzhideout.core.upgrade_hint",
                        zone.size().cost(HideoutConfig.EXPANSION_IRON_COST.get()),
                        next.horizontal(), next.vertical()));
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
