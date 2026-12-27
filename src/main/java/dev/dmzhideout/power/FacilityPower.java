package dev.dmzhideout.power;

import dev.dmzhideout.api.HideoutApi;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.PoweredFacilityBlockEntity;
import dev.dmzhideout.config.HideoutConfig;
import dev.dmzhideout.construction.FacilityOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.ForgeConfigSpec;

public final class FacilityPower {
    private FacilityPower(){}
    public enum Operation { MED_CRAFT, MED_HEAL, SALVAGE, REPAIR }
    private static ForgeConfigSpec.IntValue cost(Operation op){
        return switch(op){
            case MED_CRAFT -> HideoutConfig.MED_CRAFT_FE;
            case MED_HEAL -> HideoutConfig.MED_HEAL_FE;
            case SALVAGE -> HideoutConfig.SALVAGE_FE;
            case REPAIR -> HideoutConfig.REPAIR_FE;
        };
    }
    public record Receipt(PoweredFacilityBlockEntity entity,FacilityEnergyBuffer.Reservation debit){
        public void commit(){if(debit!=null)debit.commit();}
        public void refund(){if(debit!=null&&debit.refund())entity.setChanged();}
    }
    public static Receipt reserve(ServerPlayer player,BlockPos pos,Operation op){
        if(!HideoutConfig.REQUIRE_FACILITY_POWER.get())return new Receipt(null,null);
        var level=player.serverLevel();
        if(!level.getServer().isSameThread()||!level.hasChunkAt(pos)
                ||player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64
                ||!HideoutApi.canModify(player,pos)||!FacilityOperation.canOperate(player,pos))return null;
        boolean medical=op==Operation.MED_CRAFT||op==Operation.MED_HEAL;
        if(!level.getBlockState(pos).is(medical?HideoutBlocks.MED_STATION.get():HideoutBlocks.SALVAGE_WORKBENCH.get()))return null;
        if(!(level.getBlockEntity(pos) instanceof PoweredFacilityBlockEntity entity))return null;
        int required=cost(op).get();
        var debit=entity.reserve(required);
        if(debit==null){
            player.displayClientMessage(Component.translatable("message.dmzhideout.power.insufficient",entity.energy(),required),true);
            return null;
        }
        return new Receipt(entity,debit);
    }
    public static void show(ServerPlayer player,BlockPos pos){
        if(player.serverLevel().getBlockEntity(pos) instanceof PoweredFacilityBlockEntity entity)
            player.displayClientMessage(Component.translatable("message.dmzhideout.power.facility",entity.energy(),FacilityEnergyBuffer.CAPACITY),true);
    }
}
