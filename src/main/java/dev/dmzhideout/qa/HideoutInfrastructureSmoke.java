package dev.dmzhideout.qa;

import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.*;
import dev.dmzhideout.water.MedicalWater;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Disposable production-server fixtures. Console commands exist only under the CI launch property. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HideoutInfrastructureSmoke {
    private HideoutInfrastructureSmoke(){}
    private static final BlockPos BASE=new BlockPos(128,100,128);
    private static final IFluidHandler.FluidAction EXEC=IFluidHandler.FluidAction.EXECUTE,SIM=IFluidHandler.FluidAction.SIMULATE;
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("dmzhideout.serverSmoke"))return;
        event.getDispatcher().register(Commands.literal("dmzhideout_ci_infrastructure_reload")
                .requires(s->s.hasPermission(4)&&s.getEntity()==null&&s.getServer().isDedicatedServer())
                .executes(ctx->{
                    try{
                        verify(ctx.getSource().getLevel());
                        ctx.getSource().sendSuccess(()->Component.literal("HIDEOUT_INFRASTRUCTURE_RELOAD_PASS"),false);
                        return 1;
                    }catch(RuntimeException|LinkageError e){LogUtils.getLogger().error("HIDEOUT_INFRASTRUCTURE_RELOAD_FAIL",e);return 0;}
                }));
    }
    private static void require(boolean ok,String detail){if(!ok)throw new IllegalStateException(detail);}
    private static <T extends BlockEntity> T place(ServerLevel level,BlockPos pos,Block block,Class<T> type){
        level.getChunkAt(pos);
        require(level.setBlockAndUpdate(pos,block.defaultBlockState()),"place "+pos);
        return type.cast(level.getBlockEntity(pos));
    }
    private static IEnergyStorage energy(BlockEntity e,Direction side){
        return e.getCapability(ForgeCapabilities.ENERGY,side).orElseThrow(()->new IllegalStateException("FE port "+e.getBlockPos()));
    }
    private static IFluidHandler fluid(BlockEntity e,Direction side){
        return e.getCapability(ForgeCapabilities.FLUID_HANDLER,side).orElseThrow(()->new IllegalStateException("fluid port "+e.getBlockPos()));
    }
    private static boolean survival(){
        boolean loaded=ModList.get().isLoaded("dmzsurvival");
        require(loaded==Boolean.getBoolean("dmzhideout.survivalSmoke"),"Survival fixture identity");
        require(MedicalWater.acceptedFluid()!=Fluids.EMPTY,"medical fluid registered");
        return loaded;
    }
    public static void seed(ServerLevel level){
        boolean survival=survival();
        BlockPos g=BASE,b=BASE.east(),m=b.below(),t=BASE.offset(5,0,0),med=t.below();
        var generator=place(level,g,HideoutBlocks.GENERATOR.get(),PowerBlockEntity.class);
        var battery=place(level,b,HideoutBlocks.BATTERY.get(),PowerBlockEntity.class);
        var station=place(level,m,HideoutBlocks.MED_STATION.get(),FacilityBlockEntity.class);
        require(!energy(generator,Direction.UP).canReceive()&&!energy(battery,null).canExtract(),"generator and unsided policy");
        require(energy(battery,Direction.NORTH).receiveEnergy(1000,true)==80&&battery.energy()==0,"FE simulate");
        require(generator.addFuel(2),"fuel admission");
        PowerBlockEntity.serverTick(level,g,level.getBlockState(g),generator);
        PowerBlockEntity.serverTick(level,g,level.getBlockState(g),generator);
        require(generator.fuelTicks()==0&&generator.energy()==0&&battery.energy()==80,"generator to battery conservation");
        PowerBlockEntity.serverTick(level,b,level.getBlockState(b),battery);
        require(battery.energy()==0&&station.energy()==80&&!energy(station,Direction.UP).canExtract(),"battery to station conservation");
        var tank=place(level,t,HideoutBlocks.WATER_TANK.get(),WaterTankBlockEntity.class);
        var receiver=place(level,med,HideoutBlocks.MED_STATION.get(),FacilityBlockEntity.class);
        require(tank.bucket(true)&&tank.stored()==1000,"native bucket deposit");
        require(fluid(tank,Direction.NORTH).fill(new FluidStack(Fluids.LAVA,100),EXEC)==0,"reject lava");
        require(fluid(tank,Direction.UP).drain(100,EXEC).isEmpty(),"sided water extraction");
        FacilityBlockEntity.serverTick(level,med,level.getBlockState(med),receiver);
        if(survival){
            require(receiver.medicalWater()==0&&tank.stored()==1000,"reject native raw water with Survival");
            var block=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("dmzsurvival","water_tank"));
            require(block!=null&&!block.defaultBlockState().isAir(),"Survival water tank");
            var source=place(level,t,block,BlockEntity.class);
            require(fluid(source,Direction.UP).fill(new FluidStack(MedicalWater.acceptedFluid(),1000),EXEC)==1000,"actual Survival tank fill");
            FacilityBlockEntity.serverTick(level,med,level.getBlockState(med),receiver);
            require(receiver.medicalWater()==250&&fluid(source,Direction.DOWN).getFluidInTank(0).getAmount()==750,"Survival tank to medical station");
        }else require(receiver.medicalWater()==250&&tank.stored()==750,"native tank to station");
        for(BlockPos pos:java.util.List.of(g,b,m,t,med))level.removeBlock(pos,false);

        // Isolated persistent fixtures cannot exchange resources on later natural ticks.
        BlockPos pg=BASE.offset(0,0,6),pb=BASE.offset(3,0,6),pt=BASE.offset(6,0,6),
                pm=BASE.offset(9,0,6),ps=BASE.offset(12,0,6);
        generator=place(level,pg,HideoutBlocks.GENERATOR.get(),PowerBlockEntity.class);
        require(generator.addFuel(2),"isolated fuel");
        PowerBlockEntity.serverTick(level,pg,level.getBlockState(pg),generator);
        PowerBlockEntity.serverTick(level,pg,level.getBlockState(pg),generator);
        require(generator.energy()==80&&generator.fuelTicks()==0,"isolated generation");
        battery=place(level,pb,HideoutBlocks.BATTERY.get(),PowerBlockEntity.class);
        require(energy(battery,Direction.UP).receiveEnergy(500,false)==80&&energy(battery,Direction.EAST).receiveEnergy(80,false)==0,"shared input budget");
        tank=place(level,pt,HideoutBlocks.WATER_TANK.get(),WaterTankBlockEntity.class);
        require(tank.bucket(true)&&fluid(tank,Direction.DOWN).drain(250,SIM).getAmount()==250&&tank.stored()==1000,"tank simulate");
        station=place(level,pm,HideoutBlocks.MED_STATION.get(),FacilityBlockEntity.class);
        require(energy(station,Direction.NORTH).receiveEnergy(80,false)==80,"medical charge");
        var power=station.reserve(40);require(power!=null&&power.refund()&&station.energy()==80,"FE rollback");
        power=station.reserve(40);require(power!=null,"FE commit");power.commit();
        var input=fluid(station,Direction.NORTH);
        var clean=new FluidStack(MedicalWater.acceptedFluid(),600);
        require(input.fill(clean,SIM)==600&&station.medicalWater()==0,"medical simulate");
        require(input.fill(clean,EXEC)==600&&input.drain(1,EXEC).isEmpty(),"medical input only");
        FluidStack tagged=clean.copy();tagged.getOrCreateTag().putString("qa","reject");
        require(input.fill(tagged,EXEC)==0,"reject tagged fluid");
        if(survival)require(input.fill(new FluidStack(Fluids.WATER,100),EXEC)==0,"untreated rejected");
        var water=station.reserveWater(100);require(water!=null&&water.refund(),"water rollback");
        water=station.reserveWater(100);require(water!=null,"water commit");water.commit();
        require(station.replenishService(false)&&station.replenishService(true),"medical supplies");
        var service=station.reserveService(1,2);require(service!=null&&service.refund(),"service rollback");
        service=station.reserveService(1,2);require(service!=null,"service commit");service.commit();
        var salvage=place(level,ps,HideoutBlocks.SALVAGE_WORKBENCH.get(),PoweredFacilityBlockEntity.class);
        require(salvage.replenishService(false)&&salvage.replenishService(true),"salvage supplies");
        service=salvage.reserveService(2,5);require(service!=null,"salvage commit");service.commit();
        // No implicit resource credit on old NBT or replacement.
        var legacy=new FacilityBlockEntity(pm,HideoutBlocks.MED_STATION.get().defaultBlockState(),FacilityBlock.Kind.MED);
        legacy.load(new CompoundTag());
        require(legacy.energy()==0&&legacy.medicalWater()==0&&legacy.supplies()==0&&legacy.condition()==0,"legacy infrastructure defaults");
        verify(level);
    }
    private static <T extends BlockEntity> T saved(ServerLevel level,int x,Class<T> type){
        BlockPos pos=BASE.offset(x,0,6);level.getChunkAt(pos);
        return type.cast(level.getBlockEntity(pos));
    }
    private static void verify(ServerLevel level){
        boolean survival=survival();
        var generator=saved(level,0,PowerBlockEntity.class);
        var battery=saved(level,3,PowerBlockEntity.class);
        var tank=saved(level,6,WaterTankBlockEntity.class);
        var med=saved(level,9,FacilityBlockEntity.class);
        var salvage=saved(level,12,PoweredFacilityBlockEntity.class);
        require(generator.energy()==80&&generator.fuelTicks()==0&&battery.energy()==80,"power saved");
        require(tank.stored()==1000,"tank saved");
        require(med.energy()==40&&med.medicalWater()==500&&med.supplies()==19&&med.condition()==248,"medical saved");
        require(salvage.supplies()==18&&salvage.condition()==245,"workshop saved");
        var nbt=med.saveWithoutMetadata();
        require(nbt.getInt(survival?"MedicalVanillaWater":"MedicalPurifiedWater")==0,"inactive quality preserved");
    }
}
