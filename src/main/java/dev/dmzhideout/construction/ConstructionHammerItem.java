package dev.dmzhideout.construction;

import java.util.Locale;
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
        if (context.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getLevel() instanceof ServerLevel level)
                || !(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
        var clicked = context.getClickedPos();
        var target = ConstructionCheck.isFacility(level.getBlockState(clicked)) ? clicked : clicked.above();
        var result = ConstructionCheck.inspect(level, player, target);
        player.displayClientMessage(Component.translatable("message.dmzhideout.construction."
                + result.name().toLowerCase(Locale.ROOT)), true);
        return InteractionResult.CONSUME;
    }
}
