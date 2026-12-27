package dev.dmzhideout.water;

import dev.dmzhideout.api.HideoutApi;
import dev.dmzhideout.block.FacilityBlockEntity;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.config.HideoutConfig;
import dev.dmzhideout.construction.FacilityOperation;
import dev.dmzhideout.power.FacilityPower;
import dev.dmzhideout.maintenance.FacilityWorkResources;
import dev.dmzhideout.maintenance.FacilityService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluids;

/** Atomic preflight across both infrastructure resources.
 * A failure before work begins restores any already-reserved resource. */
public final class MedicalResources {
    private MedicalResources(){}
    public record Receipt(FacilityWorkResources.Receipt energy, FacilityBlockEntity entity, MedicalWaterBuffer.Reservation water){
        public void commit(){energy.commit();if(water!=null)water.commit();}
        public void refund(){try{energy.refund();}finally{if(water!=null&&water.refund())entity.setChanged();}}
    }
    public static Receipt reserve(ServerPlayer player,BlockPos pos,FacilityPower.Operation operation){
        if(operation!=FacilityPower.Operation.MED_CRAFT&&operation!=FacilityPower.Operation.MED_HEAL)return null;
        var energy=FacilityWorkResources.reserve(player,pos,operation);
        if(energy==null)return null;
        boolean success=false;
        MedicalWaterBuffer.Reservation water=null;
        FacilityBlockEntity entity=null;
        try{
            if(HideoutConfig.REQUIRE_FACILITY_WATER.get()){
                var level=player.serverLevel();
                if(!level.getServer().isSameThread()||!level.hasChunkAt(pos)
                        ||player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64
                        ||!HideoutApi.canModify(player,pos)||!FacilityOperation.canOperate(player,pos)
                        ||!level.getBlockState(pos).is(HideoutBlocks.MED_STATION.get())
                        ||!(level.getBlockEntity(pos) instanceof FacilityBlockEntity facility))return null;
                entity=facility;
                int cost=(operation==FacilityPower.Operation.MED_CRAFT?HideoutConfig.MED_CRAFT_MB:HideoutConfig.MED_HEAL_MB).get();
                if(MedicalWater.acceptedFluid()==Fluids.EMPTY){
                    player.displayClientMessage(Component.translatable("message.dmzhideout.water.compat_missing"),true);
                    return null;
                }
                water=entity.reserveWater(cost);
                if(water==null){
                    player.displayClientMessage(Component.translatable("message.dmzhideout.water.med_insufficient",entity.medicalWater(),cost),true);
                    return null;
                }
            }
            var receipt=new Receipt(energy,entity,water);
            success=true;return receipt;
        }finally{
            if(!success){
                try{energy.refund();}finally{if(water!=null&&water.refund())entity.setChanged();}
            }
        }
    }
    public static void show(ServerPlayer player,FacilityBlockEntity entity){
        boolean power=HideoutConfig.REQUIRE_FACILITY_POWER.get(),water=HideoutConfig.REQUIRE_FACILITY_WATER.get();
        boolean service=FacilityService.required();
        if(!power&&!water&&!service)return;
        var message=Component.empty();
        if(power)message.append(Component.translatable("message.dmzhideout.power.facility",entity.energy(),dev.dmzhideout.power.FacilityEnergyBuffer.CAPACITY));
        if(water){
            if(power)message.append(" | ");
            message.append(Component.translatable("message.dmzhideout.water.med_status",entity.medicalWater(),MedicalWaterBuffer.CAPACITY,
                    Component.translatable(MedicalWater.quality()==MedicalWaterBuffer.Quality.PURIFIED?"message.dmzhideout.water.purified":"message.dmzhideout.water.vanilla")));
        }
        if(service){
            if(power||water)message.append(" | ");
            message.append(FacilityService.status(entity,false));
        }
        player.displayClientMessage(message,true);
    }
}
