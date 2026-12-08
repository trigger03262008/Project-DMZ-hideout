package dev.dmzhideout.construction;

import java.util.Locale;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.registries.ForgeRegistries;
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
    private record Pending(ServerLevel level, BlockPos pos, Block block, BlockEvent.EntityPlaceEvent event) {}
    private static final Map<MinecraftServer,List<Pending>> PENDING=new HashMap<>();

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void queueAccepted(BlockEvent.EntityPlaceEvent event) {
        if(event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ServerPlayer player)
                || !player.getOffhandItem().is(HideoutBlocks.CONSTRUCTION_HAMMER.get())
                || !ConstructionCheck.isFacility(event.getPlacedBlock())) return;
        PENDING.computeIfAbsent(level.getServer(),ignored->new ArrayList<>())
                .add(new Pending(level,event.getPos().immutable(),event.getPlacedBlock().getBlock(),event));
    }

    public static void removed(ServerLevel level,BlockPos pos) {
        FacilityConstructionData.of(level).remove(pos);
        var pending=PENDING.get(level.getServer());
        if(pending!=null) pending.removeIf(p->p.level()==level && p.pos().equals(pos));
    }

    @SubscribeEvent public static void commit(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END) return;
        var entries=PENDING.remove(event.getServer());
        if(entries==null) return;
        for(var p:entries) {
            if(p.event().isCanceled() || !p.level().hasChunkAt(p.pos())
                    || !p.level().getBlockState(p.pos()).is(p.block())) continue;
            FacilityConstructionData.of(p.level()).enroll(p.pos(),ForgeRegistries.BLOCKS.getKey(p.block()));
        }
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) {
        PENDING.remove(event.getServer());
    }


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
