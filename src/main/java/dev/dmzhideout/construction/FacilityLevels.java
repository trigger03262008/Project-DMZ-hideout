package dev.dmzhideout.construction;

import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.zone.SafeZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

/** Read-only server view: one source of truth for each facility type. */
public final class FacilityLevels {
    public record Info(int tier,int maxTier,boolean enrolled,FacilityLifecycle.Status status) {}
    private FacilityLevels() {}

    public static Info inspect(ServerPlayer player,BlockPos pos) {
        if(player==null || pos==null || player instanceof FakePlayer || player.isSpectator() || !player.isAlive())
            return null;
        ServerLevel level=player.serverLevel();
        if(!level.hasChunkAt(pos)) return null;
        var state=level.getBlockState(pos);
        if(!ConstructionCheck.isFacility(state)) return null;
        var zones=SafeZoneSavedData.of(level);
        var zone=zones.at(level,pos);
        if(zone!=null && !zones.isOwner(player,zone)) return null;
        var id=ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if(id==null) return null;
        var data=FacilityConstructionData.of(level);
        boolean enrolled=data.matches(pos,id);
        int tier,max;
        if(level.getBlockEntity(pos) instanceof StashBlockEntity stash) {
            if(!stash.canAccess(player)) return null;
            tier=stash.tier();
            max=StashBlockEntity.MAX_LEVEL;
        } else if(FacilityLevelRules.managedLevel(id.getPath())) {
            tier=data.tier(pos,id);
            max=FacilityLevelRules.MAX;
        } else return null;
        return new Info(tier,max,enrolled,FacilityOperation.status(level,pos,player));
    }

    /** Zero means unavailable; callers must still validate facility type and proximity for transactions. */
    public static int operationalTier(ServerPlayer player,BlockPos pos) {
        Info info=inspect(player,pos);
        return info!=null && FacilityLifecycle.allowsOperation(info.status()) ? info.tier() : 0;
    }

    static void report(ServerPlayer player,BlockPos pos) {
        Info info=inspect(player,pos);
        if(info!=null) player.sendSystemMessage(Component.translatable(
                "message.dmzhideout.facility.level",info.tier(),info.maxTier()));
    }
}
