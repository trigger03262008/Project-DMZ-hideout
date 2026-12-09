package dev.dmzhideout.construction;

import dev.dmzhideout.block.StashBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

/** Explicit opt-in registration. Never moves items or changes the facility block. */
public final class FacilityRegistration {
    private FacilityRegistration() {}

    static void register(ServerLevel level,ServerPlayer player,BlockPos pos) {
        if(player instanceof FakePlayer || player.isSpectator() || !player.isAlive()
                || player.serverLevel()!=level || !level.hasChunkAt(pos)
                || player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64) {
            message(player,"registration_denied"); return;
        }
        var state=level.getBlockState(pos);
        if(!ConstructionCheck.isFacility(state)) { message(player,"registration_denied"); return; }
        // The zone owner cannot enroll another player's private or shared Stash.
        if(level.getBlockEntity(pos) instanceof StashBlockEntity stash && !stash.isOwner(player)) {
            message(player,"registration_denied"); return;
        }
        var result=ConstructionCheck.inspect(level,player,pos,state.getBlock());
        if(result!=ConstructionCheck.Result.FORMED) {
            message(player,result.name().toLowerCase(java.util.Locale.ROOT)); return;
        }
        var id=ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if(id==null) { message(player,"registration_denied"); return; }
        var data=FacilityConstructionData.of(level);
        if(data.matches(pos,id)) { message(player,"already_registered"); return; }
        data.enroll(pos,id);
        message(player,"registered");
    }

    private static void message(ServerPlayer player,String key) {
        player.displayClientMessage(Component.translatable("message.dmzhideout.construction."+key),true);
    }
}
