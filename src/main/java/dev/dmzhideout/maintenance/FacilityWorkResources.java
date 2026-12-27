package dev.dmzhideout.maintenance;

import dev.dmzhideout.power.FacilityPower;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Reserve power and maintenance together; release power if operating supplies fail. */
public final class FacilityWorkResources {
    private FacilityWorkResources(){}
    public record Receipt(FacilityPower.Receipt energy, FacilityService.Receipt service){
        public void commit(){try{energy.commit();}finally{service.commit();}}
        public void refund(){try{energy.refund();}finally{service.refund();}}
    }
    public static Receipt reserve(ServerPlayer player,BlockPos pos,FacilityPower.Operation operation){
        var energy=FacilityPower.reserve(player,pos,operation);
        if(energy==null)return null;
        FacilityService.Receipt service=null;
        boolean success=false;
        try{
            service=FacilityService.reserve(player,pos,operation);
            if(service==null)return null;
            var receipt=new Receipt(energy,service);
            success=true;return receipt;
        }finally{
            if(!success){try{energy.refund();}finally{if(service!=null)service.refund();}}
        }
    }
}
