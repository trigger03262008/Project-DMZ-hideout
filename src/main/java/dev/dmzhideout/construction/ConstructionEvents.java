package dev.dmzhideout.construction;

import java.util.Locale;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Opt-in construction mode. Vanilla BlockItem/Forge own placement and item consumption. */
@Mod.EventBusSubscriber(modid = DMZHideout.MOD_ID)
public final class ConstructionEvents {
    private ConstructionEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ServerPlayer player)
                || !player.getOffhandItem().is(HideoutBlocks.CONSTRUCTION_HAMMER.get())
                || !ConstructionCheck.isFacility(event.getPlacedBlock())) return;
        var result = ConstructionCheck.inspect(level, player, event.getPos(), event.getPlacedBlock().getBlock());
        if (result == ConstructionCheck.Result.FORMED) return;
        // Forge rolls back the normal placement snapshot and restores its item.
        event.setCanceled(true);
        player.displayClientMessage(Component.translatable("message.dmzhideout.construction."
                + result.name().toLowerCase(Locale.ROOT)), true);
    }
}
