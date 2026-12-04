package dev.dmzhideout.zone;

import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.config.HideoutConfig;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.block.HideoutBlocks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Early, server-side protection guards. For automation and mob griefing the
 * first slice is conservative: non-player actors cannot edit protected terrain.
 * Full integration with team-aware machines is a future explicit extension.
 */
@Mod.EventBusSubscriber(modid = DMZHideout.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SafeZoneEvents {
    private SafeZoneEvents() { }

    // Server-thread only. A queued event is read after Forge's entire placement
    // dispatch (including other LOWEST subscribers) and snapshot rollback.
    private record Placement(ServerLevel level, BlockPos pos, ServerPlayer player) { }
    private static final Map<MinecraftServer, CoreClaimQueue<Placement>> PENDING = new HashMap<>();

    private static boolean canReserve(ServerLevel level, BlockPos pos, String owner) {
        SafeZoneSavedData data = SafeZoneSavedData.of(level);
        CoreExpansion size = data.sizeFor(owner);
        if (!data.canClaim(level, pos, owner, size)) return false;
        CoreClaimQueue<Placement> queue = PENDING.get(level.getServer());
        return queue == null || !queue.conflicts(owner, level.dimension().location().toString(),
                pos.getX(), pos.getY(), pos.getZ(), size.horizontal(), size.vertical());
    }

    public static boolean hasPendingOwner(ServerLevel level, String owner) {
        CoreClaimQueue<Placement> queue = PENDING.get(level.getServer());
        return queue != null && queue.hasOwner(owner);
    }

    public static boolean canExpandPending(ServerLevel level, BlockPos pos, String owner, CoreExpansion size) {
        CoreClaimQueue<Placement> queue = PENDING.get(level.getServer());
        return queue == null || (!queue.hasOwner(owner) && !queue.conflicts(owner,
                level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ(),
                size.horizontal(), size.vertical()));
    }

    /** Called only when a physical core is actually replaced on the server. */
    public static void invalidateCorePlacement(ServerLevel level, BlockPos pos) {
        CoreClaimQueue<Placement> queue = PENDING.get(level.getServer());
        if (queue != null) queue.invalidate(level.dimension().location().toString(),
                pos.getX(), pos.getY(), pos.getZ());
    }

    private static boolean isSafe(ServerLevel world, BlockPos pos) {
        return SafeZoneSavedData.of(world).at(world, pos) != null;
    }

    private static boolean denied(ServerLevel level, BlockPos pos, Entity actor) {
        SafeZoneSavedData data = SafeZoneSavedData.of(level);
        SafeZoneSavedData.Zone zone = data.at(level, pos);
        return zone != null && (!(actor instanceof ServerPlayer player) ||
                !data.isOwner(player, zone));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (denied(level, event.getPos(), event.getPlayer())) {
            event.setCanceled(true);
            return;
        }
        if (level.getBlockEntity(event.getPos()) instanceof StashBlockEntity stash) {
            // Personal stash remains private even in an otherwise shared base.
            if (!(event.getPlayer() instanceof ServerPlayer player)
                    || !stash.isOwner(player) || !stash.isEmpty()) {
                event.setCanceled(true);
                event.getPlayer().displayClientMessage(Component.literal(
                        "Stash: 所有者本人が空にしてから回収してください"),true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void placeBlock(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (denied(level, event.getPos(), event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        // Forge rolls back canceled placement snapshots and restores the item.
        if (event.getPlacedBlock().is(HideoutBlocks.HIDEOUT_CORE.get()) &&
                event.getEntity() instanceof ServerPlayer player &&
                !canReserve(level, event.getPos(), SafeZoneSavedData.ownerKey(player))) {
            player.displayClientMessage(Component.translatable(
                    "message.dmzhideout.core.overlap"), true);
            event.setCanceled(true);
        }
    }

    // Reserve, but do not mutate SavedData until all event handlers have run.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerCore(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level) ||
                !(event.getEntity() instanceof ServerPlayer player) ||
                !event.getPlacedBlock().is(HideoutBlocks.HIDEOUT_CORE.get())) return;
        String owner = SafeZoneSavedData.ownerKey(player);
        BlockPos pos = event.getPos().immutable();
        if (!canReserve(level, pos, owner)) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable(
                    "message.dmzhideout.core.overlap"), true);
            return;
        }
        CoreExpansion size = SafeZoneSavedData.of(level).sizeFor(owner);
        PENDING.computeIfAbsent(level.getServer(), ignored -> new CoreClaimQueue<>())
                .add(owner, level.dimension().location().toString(),
                        pos.getX(), pos.getY(), pos.getZ(), event::isCanceled,
                        new Placement(level, pos, player), size.horizontal(), size.vertical());
    }

    @SubscribeEvent
    public static void finishCoreClaims(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        CoreClaimQueue<Placement> queue = PENDING.remove(event.getServer());
        if (queue == null) return;
        for (CoreClaimQueue.Entry<Placement> entry : queue.drainAccepted()) {
            Placement placement = entry.payload();
            ServerLevel level = placement.level();
            BlockPos pos = placement.pos();
            if (!level.hasChunkAt(pos) ||
                    !level.getBlockState(pos).is(HideoutBlocks.HIDEOUT_CORE.get())) continue;
            SafeZoneSavedData data = SafeZoneSavedData.of(level);
            String owner = entry.owner();
            // Revalidate live claims. Never remove an already placed block or
            // consume/refund inventory here: Forge owns the original transaction.
            if (!data.canClaim(level, pos, owner)) {
                placement.player().displayClientMessage(Component.translatable(
                        "message.dmzhideout.core.inactive"), true);
                continue;
            }
            boolean relocated = data.activeZones().stream()
                    .anyMatch(zone -> zone.ownerKey().equals(owner));
            data.claim(level, pos, owner);
            placement.player().displayClientMessage(Component.translatable(
                    relocated ? "message.dmzhideout.core.relocated" : "message.dmzhideout.core.activated",
                    data.sizeFor(owner).horizontal(), data.sizeFor(owner).vertical()), false);
        }
    }

    @SubscribeEvent
    public static void discardPending(ServerStoppedEvent event) {
        PENDING.remove(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void changeFluid(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && isSafe(level, event.getPos())) {
            // Forge's fluid hook consumes the replacement BlockState; canceling
            // alone is not reliable across 1.20.x Forge versions.
            event.setNewState(event.getOriginalState());
            if (event.isCancelable()) event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interactBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide ||
                !(event.getEntity() instanceof ServerPlayer player) ||
                !(event.getLevel() instanceof ServerLevel level)) return;
        if (HideoutConfig.PREVENT_FOREIGN_INTERACTION.get() &&
                denied(level, event.getPos(), player)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void leftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide ||
                !(event.getEntity() instanceof ServerPlayer player) ||
                !(event.getLevel() instanceof ServerLevel level)) return;
        if (denied(level, event.getPos(), player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interactEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide ||
                !(event.getEntity() instanceof ServerPlayer player) ||
                !(event.getLevel() instanceof ServerLevel level)) return;
        if (HideoutConfig.PREVENT_FOREIGN_INTERACTION.get() &&
                denied(level, event.getTarget().blockPosition(), player)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    private static boolean denyDamage(net.minecraft.world.damagesource.DamageSource source,
                                      Entity target) {
        if (target instanceof ServerPlayer victim &&
                victim.level() instanceof ServerLevel level &&
                HideoutConfig.PROTECT_FROM_DAMAGE.get() &&
                isSafe(level, victim.blockPosition())) return true;
        // Prevent invulnerable sniping *from* the safe zone.
        Entity attacker = source.getEntity();
        return attacker instanceof ServerPlayer player &&
                player.level() instanceof ServerLevel level &&
                isSafe(level, player.blockPosition());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(LivingAttackEvent event) {
        if (denyDamage(event.getSource(), event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingHurtEvent event) {
        if (denyDamage(event.getSource(), event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void pistonMove(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var resolver = event.getStructureHelper();
        if (resolver == null || !resolver.resolve()) {
            // Conservative boundary guard if a movement helper is not provided.
            if (isSafe(level, event.getPos()) || isSafe(level, event.getFaceOffsetPos()))
                event.setCanceled(true);
            return;
        }
        for (BlockPos pos : resolver.getToDestroy()) {
            if (isSafe(level, pos)) { event.setCanceled(true); return; }
        }
        for (BlockPos pos : resolver.getToPush()) {
            // Cannot move an outsider's block into, or an owner's block out of,
            // the claim. Piston automation is intentionally untrusted for now.
            if (isSafe(level, pos) || isSafe(level, pos.relative(resolver.getPushDirection()))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void explosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        // A blast in / near a base must not remove its protected blocks.
        event.getAffectedBlocks().removeIf(pos -> isSafe(level, pos)
                || level.getBlockEntity(pos) instanceof StashBlockEntity stash &&
                        !stash.isEmpty());
        if (HideoutConfig.PROTECT_FROM_DAMAGE.get())
            event.getAffectedEntities().removeIf(entity ->
                    entity instanceof ServerPlayer player &&
                    isSafe(level, player.blockPosition()));
    }
}
