package dev.dmzhideout.api;

import dev.dmzhideout.block.PowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Read-only status bridge. Mutation is through server-side Forge Energy ports. */
public final class PowerApi {
    private PowerApi(){}
    public record Status(boolean generator,int storedFE,int capacityFE,int fuelTicks){}
    public static Status inspect(ServerPlayer player,BlockPos pos){
        if(player==null||pos==null||!player.isAlive()||player.isSpectator()
                ||player instanceof net.minecraftforge.common.util.FakePlayer)return null;
        var level=player.serverLevel();
        if(!level.getServer().isSameThread()||!level.hasChunkAt(pos)
                ||!HideoutApi.canModify(player,pos))return null;
        if(!(level.getBlockEntity(pos) instanceof PowerBlockEntity power)||power.isRemoved())return null;
        return new Status(power.isGenerator(),power.energy(),power.capacity(),power.fuelTicks());
    }
}
