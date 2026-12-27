package dev.dmzhideout.api;

import dev.dmzhideout.block.WaterTankBlockEntity;
import dev.dmzhideout.water.WaterBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;

/** Read-only status bridge; the water represents unclassified vanilla water, not safe drinking water. */
public final class WaterApi {
    private WaterApi(){}
    public record Status(int storedMb,int capacityMb){}
    public static Status inspect(ServerPlayer player,BlockPos pos){
        if(player==null||pos==null||!player.isAlive()||player.isSpectator()||player instanceof FakePlayer)return null;
        var level=player.serverLevel();
        if(!level.getServer().isSameThread()||!level.hasChunkAt(pos)||!HideoutApi.canModify(player,pos))return null;
        if(!(level.getBlockEntity(pos) instanceof WaterTankBlockEntity tank)||tank.isRemoved())return null;
        return new Status(tank.stored(),WaterBuffer.CAPACITY);
    }
}
