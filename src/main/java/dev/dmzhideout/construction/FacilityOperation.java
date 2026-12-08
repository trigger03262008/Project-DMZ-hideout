package dev.dmzhideout.construction;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;

/** Server-thread only. No periodic world scans: evaluate the live footprint at use. */
public final class FacilityOperation {
    private FacilityOperation() {}

    public static FacilityLifecycle.Status status(ServerLevel level,BlockPos pos,ServerPlayer player) {
        if(level==null || pos==null || player==null || player.serverLevel()!=level || player.isSpectator()
                || player instanceof net.minecraftforge.common.util.FakePlayer || !player.isAlive())
            return FacilityLifecycle.Status.OFFLINE;
        if(!level.hasChunkAt(pos)) return FacilityLifecycle.Status.UNLOADED;
        var state=level.getBlockState(pos);
        if(!ConstructionCheck.isFacility(state)) return FacilityLifecycle.Status.OFFLINE;
        if(level.getBlockEntity(pos) instanceof dev.dmzhideout.block.StashBlockEntity stash
                && !stash.canAccess(player)) return FacilityLifecycle.Status.OFFLINE;
        if(ConstructionEvents.awaitingCommit(level,pos,state.getBlock()))
            return FacilityLifecycle.Status.PENDING;
        var id=ForgeRegistries.BLOCKS.getKey(state.getBlock());
        boolean enrolled=FacilityConstructionData.of(level).matches(pos,id);
        if(!enrolled) return FacilityLifecycle.status(true,false,false,
                dev.dmzhideout.config.HideoutConfig.REQUIRE_REGISTERED_OPERATION.get());
        var result=ConstructionCheck.inspect(level,player,pos,state.getBlock());
        if(result==ConstructionCheck.Result.UNLOADED) return FacilityLifecycle.Status.UNLOADED;
        return FacilityLifecycle.status(true,true,result==ConstructionCheck.Result.FORMED);
    }

    public static boolean canOperate(ServerPlayer player,BlockPos pos) {
        return player!=null && FacilityLifecycle.allowsOperation(status(player.serverLevel(),pos,player));
    }

    public static boolean canOperate(ServerLevel level,BlockPos pos,ServerPlayer player) {
        return player!=null && player.serverLevel()==level &&
                FacilityLifecycle.allowsOperation(status(level,pos,player));
    }

    public static void warn(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.dmzhideout.construction.offline"),true);
    }

    public static void report(ServerPlayer player,BlockPos pos) {
        var result=status(player.serverLevel(),pos,player);
        player.sendSystemMessage(Component.translatable("message.dmzhideout.construction.state."
                +result.name().toLowerCase(java.util.Locale.ROOT)));
    }
}
