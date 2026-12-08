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
import dev.dmzhideout.config.HideoutConfig;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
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
    private record Removed(ServerLevel level,BlockPos pos,Block oldBlock) {}
    private static final Map<MinecraftServer,List<Removed>> REMOVALS=new HashMap<>();

    static boolean awaitingCommit(ServerLevel level,BlockPos pos,Block block) {
        var pending=PENDING.get(level.getServer());
        return pending!=null && pending.stream().anyMatch(p->p.level()==level && p.pos().equals(pos)
                && p.block()==block && !p.event().isCanceled());
    }

    private static ConstructionMode.Decision decision(BlockEvent.EntityPlaceEvent event) {
        boolean real=event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer);
        boolean hammer=real && ((ServerPlayer)event.getEntity()).getOffhandItem()
                .is(HideoutBlocks.CONSTRUCTION_HAMMER.get());
        return ConstructionMode.placement(HideoutConfig.REQUIRE_CONSTRUCTION_PLACEMENT.get(),real,hammer);
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void hammerInteraction(PlayerInteractEvent.RightClickBlock event) {
        if(event.getHand()!=InteractionHand.MAIN_HAND
                || !event.getItemStack().is(HideoutBlocks.CONSTRUCTION_HAMMER.get())
                || !ConstructionCheck.isFacility(event.getLevel().getBlockState(event.getPos()))) return;
        // Handle before facility GUI consumes the click. Existing protection runs at HIGHEST.
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if(event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ServerPlayer player) {
            if(player.isShiftKeyDown()) FacilityUpgrades.handleSneakUse(level,player,event.getPos());
            else ConstructionHammerItem.inspectFacility(level,player,event.getPos());
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void queueAccepted(BlockEvent.EntityPlaceEvent event) {
        if(event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)
                || !ConstructionCheck.isFacility(event.getPlacedBlock())
                || decision(event)!=ConstructionMode.Decision.VALIDATE) return;
        PENDING.computeIfAbsent(level.getServer(),ignored->new ArrayList<>())
                .add(new Pending(level,event.getPos().immutable(),event.getPlacedBlock().getBlock(),event));
    }

    public static void removed(ServerLevel level,BlockPos pos,Block oldBlock) {
        switch(FacilityPlacementPolicy.removal(level.restoringBlockSnapshots,level.captureBlockSnapshots)) {
            case IGNORE_RESTORE -> { return; }
            case DEFER_CAPTURE -> {
                REMOVALS.computeIfAbsent(level.getServer(),ignored->new ArrayList<>())
                        .add(new Removed(level,pos.immutable(),oldBlock));
                return;
            }
            case REMOVE_NOW -> {
                FacilityConstructionData.of(level).remove(pos);
                var pending=PENDING.get(level.getServer());
                if(pending!=null) pending.removeIf(p->p.level()==level && p.pos().equals(pos));
            }
        }
    }

    @SubscribeEvent public static void commit(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END) return;
        var removals=REMOVALS.remove(event.getServer());
        if(removals!=null) for(var removed:removals) {
            if(!removed.level().hasChunkAt(removed.pos())) continue;
            if(FacilityPlacementPolicy.clearCapturedRecord(true,
                    removed.level().getBlockState(removed.pos()).is(removed.oldBlock())))
                FacilityConstructionData.of(removed.level()).remove(removed.pos());
        }
        var entries=PENDING.remove(event.getServer());
        if(entries==null) return;
        for(var p:entries) {
            if(!FacilityPlacementPolicy.commit(p.event().isCanceled(),p.level().hasChunkAt(p.pos()),
                    p.level().hasChunkAt(p.pos()) && p.level().getBlockState(p.pos()).is(p.block()))) continue;
            FacilityConstructionData.of(p.level()).enroll(p.pos(),ForgeRegistries.BLOCKS.getKey(p.block()));
        }
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) {
        PENDING.remove(event.getServer());
        REMOVALS.remove(event.getServer());
    }


    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !ConstructionCheck.isFacility(event.getPlacedBlock())) return;
        var mode=decision(event);
        if(mode==ConstructionMode.Decision.LEGACY) return;
        if(mode==ConstructionMode.Decision.DENY) {
            event.setCanceled(true);
            if(event.getEntity() instanceof ServerPlayer player)
                player.displayClientMessage(Component.translatable("message.dmzhideout.construction.hammer_required"),true);
            return;
        }
        ServerPlayer player=(ServerPlayer)event.getEntity();
        var result = ConstructionCheck.inspect(level, player, event.getPos(), event.getPlacedBlock().getBlock());
        if (result == ConstructionCheck.Result.FORMED) return;
        // Forge rolls back the normal placement snapshot and restores its item.
        event.setCanceled(true);
        player.displayClientMessage(Component.translatable("message.dmzhideout.construction."
                + result.name().toLowerCase(Locale.ROOT)), true);
    }
}
