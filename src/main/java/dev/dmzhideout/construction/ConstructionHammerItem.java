package dev.dmzhideout.construction;

import java.util.Locale;
import dev.dmzhideout.block.HideoutBlocks;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Preview only: never edits the world, inventory or SavedData. */
public final class ConstructionHammerItem extends Item {
    public ConstructionHammerItem(Properties properties) { super(properties); }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (context.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getLevel() instanceof ServerLevel level)
                || !(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        var clicked = context.getClickedPos();
        var clickedState = level.getBlockState(clicked);
        if (ConstructionCheck.isFacility(clickedState)) {
            if (player.isShiftKeyDown()) FacilityUpgrades.handleSneakUse(level,player,clicked);
            else inspectFacility(level,player,clicked);
        } else if (player.getOffhandItem().getItem() instanceof BlockItem item
                && ConstructionCheck.isFacility(item.getBlock().defaultBlockState())) {
            report(player, level, clicked.above(), item.getBlock(), true);
        } else {
            ConstructionPreview.clear(player);
            for (Block facility : java.util.List.of(HideoutBlocks.STASH.get(), HideoutBlocks.MED_STATION.get(),
                    HideoutBlocks.TRADING_CENTER.get(), HideoutBlocks.SALVAGE_WORKBENCH.get()))
                report(player, level, clicked.above(), facility, false);
        }
        return InteractionResult.CONSUME;
    }
    static void inspectFacility(ServerLevel level,ServerPlayer player,net.minecraft.core.BlockPos pos) {
        if(!level.hasChunkAt(pos) || player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64) return;
        var state=level.getBlockState(pos);
        if(!ConstructionCheck.isFacility(state)) return;
        if(level.getBlockEntity(pos) instanceof dev.dmzhideout.block.StashBlockEntity stash && !stash.canAccess(player)) {
            player.displayClientMessage(Component.translatable("message.dmzhideout.construction.denied"),true);
            return;
        }
        report(player,level,pos,state.getBlock(),true);
        FacilityOperation.report(player,pos);
        FacilityLevels.report(player,pos);
        FacilityUpgrades.report(player,pos);
    }

    private static void report(ServerPlayer player, ServerLevel level, net.minecraft.core.BlockPos target,
                               Block facility, boolean actionbar) {
        var result = ConstructionCheck.inspect(level,player,target,facility);
        if (actionbar) ConstructionPreview.start(player,level,target,facility);
        player.displayClientMessage(Component.translatable("message.dmzhideout.construction.preview",
                facility.getName(), Component.translatable("message.dmzhideout.construction."
                        + result.name().toLowerCase(Locale.ROOT))),actionbar);
    }
}
