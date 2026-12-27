package dev.dmzhideout.maintenance;

import dev.dmzhideout.api.HideoutApi;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.PoweredFacilityBlockEntity;
import dev.dmzhideout.config.HideoutConfig;
import dev.dmzhideout.construction.FacilityOperation;
import dev.dmzhideout.power.FacilityPower;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;

/** Existing station blocks own their consumables and condition. No global player storage. */
public final class FacilityService {
    private FacilityService(){}
    public static boolean required(){return HideoutConfig.REQUIRE_FACILITY_SUPPLIES.get()||HideoutConfig.REQUIRE_FACILITY_MAINTENANCE.get();}
    private static int supplyCost(FacilityPower.Operation op){
        return HideoutConfig.REQUIRE_FACILITY_SUPPLIES.get()?switch(op){
            case MED_CRAFT -> HideoutConfig.MED_CRAFT_SUPPLIES.get();
            case MED_HEAL -> HideoutConfig.MED_HEAL_SUPPLIES.get();
            case SALVAGE -> HideoutConfig.SALVAGE_SUPPLIES.get();
            case REPAIR -> HideoutConfig.REPAIR_SUPPLIES.get();
        }:0;
    }
    private static int wear(FacilityPower.Operation op){
        return HideoutConfig.REQUIRE_FACILITY_MAINTENANCE.get()?switch(op){
            case MED_CRAFT -> HideoutConfig.MED_CRAFT_WEAR.get();
            case MED_HEAL -> HideoutConfig.MED_HEAL_WEAR.get();
            case SALVAGE -> HideoutConfig.SALVAGE_WEAR.get();
            case REPAIR -> HideoutConfig.REPAIR_WEAR.get();
        }:0;
    }
    public record Receipt(PoweredFacilityBlockEntity entity,FacilityServiceBuffer.Reservation debit){
        public void commit(){if(debit!=null)debit.commit();}
        public void refund(){if(debit!=null&&debit.refund())entity.setChanged();}
    }
    private static PoweredFacilityBlockEntity station(ServerPlayer player,BlockPos pos,boolean medical){
        if(player==null||pos==null||player.isSpectator()||!player.isAlive()||player instanceof FakePlayer)return null;
        var level=player.serverLevel();
        if(!level.getServer().isSameThread()||!level.hasChunkAt(pos)
                ||player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64
                ||!HideoutApi.canModify(player,pos)||!FacilityOperation.canOperate(player,pos)
                ||!level.getBlockState(pos).is(medical?HideoutBlocks.MED_STATION.get():HideoutBlocks.SALVAGE_WORKBENCH.get())
                ||!(level.getBlockEntity(pos) instanceof PoweredFacilityBlockEntity entity)||entity.isRemoved())return null;
        return entity;
    }
    public static Receipt reserve(ServerPlayer player,BlockPos pos,FacilityPower.Operation op){
        if(!required())return new Receipt(null,null);
        boolean medical=op==FacilityPower.Operation.MED_CRAFT||op==FacilityPower.Operation.MED_HEAL;
        var entity=station(player,pos,medical);
        if(entity==null)return null;
        int s=supplyCost(op),c=wear(op);
        var debit=entity.reserveService(s,c);
        if(debit==null){
            player.displayClientMessage(Component.translatable("message.dmzhideout.service.insufficient",entity.supplies(),s,entity.condition(),c),true);
            return null;
        }
        return new Receipt(entity,debit);
    }
    /** Returns true only for recognized service items, even if the transaction was denied. */
    public static boolean replenish(ServerPlayer player,BlockPos pos,ItemStack held,boolean medical){
        boolean kit=held.is(HideoutBlocks.MAINTENANCE_KIT.get());
        boolean pack=held.is(medical?HideoutBlocks.MEDICAL_SUPPLY_PACK.get():HideoutBlocks.WORKSHOP_SUPPLY_PACK.get());
        if(!kit&&!pack)return false;
        var entity=station(player,pos,medical);
        if(entity==null){
            player.displayClientMessage(Component.translatable("message.dmzhideout.power.denied"),true);
            return true;
        }
        if(!entity.replenishService(kit)){
            player.displayClientMessage(Component.translatable("message.dmzhideout.service.full"),true);
            return true;
        }
        if(!player.getAbilities().instabuild)held.shrink(1);
        player.getInventory().setChanged();
        player.displayClientMessage(status(entity,true),true);
        return true;
    }
    public static Component status(PoweredFacilityBlockEntity entity,boolean always){
        var out=Component.empty();
        if(always||HideoutConfig.REQUIRE_FACILITY_SUPPLIES.get())
            out.append(Component.translatable("message.dmzhideout.service.supplies",entity.supplies(),FacilityServiceBuffer.SUPPLY_CAPACITY));
        if(always||HideoutConfig.REQUIRE_FACILITY_MAINTENANCE.get()){
            if(always||HideoutConfig.REQUIRE_FACILITY_SUPPLIES.get())out.append(" | ");
            out.append(Component.translatable("message.dmzhideout.service.condition",entity.condition(),FacilityServiceBuffer.CONDITION_CAPACITY));
        }
        return out;
    }
}
