package dev.dmzhideout.block;

import dev.dmzhideout.zone.SafeZoneSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** Reject overlapping claims before vanilla writes a block or consumes an item. */
public final class HideoutCoreItem extends BlockItem {
    public HideoutCoreItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel level &&
                context.getPlayer() instanceof ServerPlayer player) {
            SafeZoneSavedData data = SafeZoneSavedData.of(level);
            if (!data.canClaim(level, context.getClickedPos(), SafeZoneSavedData.ownerKey(player))) {
                player.displayClientMessage(Component.translatable(
                        "message.dmzhideout.core.overlap"), true);
                return InteractionResult.FAIL;
            }
        }
        return super.place(context);
    }
}
