package dev.dmzhideout.block;

import dev.dmzhideout.menu.MedMenu;
import dev.dmzhideout.water.MedicalWater;
import dev.dmzhideout.water.MedicalWaterBuffer;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import dev.dmzhideout.menu.TradeMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FacilityBlockEntity extends PoweredFacilityBlockEntity implements MenuProvider {
    private final FacilityBlock.Kind kind;
    private final MedicalWaterBuffer water=new MedicalWaterBuffer();
    private LazyOptional<IFluidHandler> waterInput;

    public FacilityBlockEntity(BlockPos pos, BlockState state, FacilityBlock.Kind kind) {
        super(kind == FacilityBlock.Kind.MED ? HideoutBlocks.MED_ENTITY.get() :
                HideoutBlocks.TRADE_ENTITY.get(), pos, state, kind == FacilityBlock.Kind.MED);
        this.kind = kind;
        initWaterCap();
    }

    private boolean waterServer(){
        return kind==FacilityBlock.Kind.MED&&!isRemoved()&&level instanceof ServerLevel server&&server.getServer().isSameThread();
    }
    private void initWaterCap(){
        waterInput=LazyOptional.of(()->new IFluidHandler(){
            @Override public int getTanks(){return 1;}
            @Override public FluidStack getFluidInTank(int tank){
                var fluid=MedicalWater.acceptedFluid();
                return tank==0&&medicalWater()>0&&fluid!=Fluids.EMPTY?new FluidStack(fluid,medicalWater()):FluidStack.EMPTY;
            }
            @Override public int getTankCapacity(int tank){return tank==0?MedicalWaterBuffer.CAPACITY:0;}
            @Override public boolean isFluidValid(int tank,FluidStack resource){return tank==0&&MedicalWater.accepts(resource);}
            @Override public int fill(FluidStack resource,FluidAction action){
                if(!waterServer()||!isFluidValid(0,resource))return 0;
                int n=water.receive(MedicalWater.quality(),resource.getAmount(),action.simulate());
                if(action.execute()&&n>0)setChanged();
                return n;
            }
            @Override public FluidStack drain(FluidStack resource,FluidAction action){return FluidStack.EMPTY;}
            @Override public FluidStack drain(int maxDrain,FluidAction action){return FluidStack.EMPTY;}
        });
    }
    public int medicalWater(){return water.stored(MedicalWater.quality());}
    public MedicalWaterBuffer.Reservation reserveWater(int cost){
        if(!waterServer()||MedicalWater.acceptedFluid()==Fluids.EMPTY)return null;
        var reservation=water.reserve(MedicalWater.quality(),cost);
        if(reservation!=null)setChanged();
        return reservation;
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
        if(cap==ForgeCapabilities.FLUID_HANDLER&&kind==FacilityBlock.Kind.MED&&!isRemoved())return waterInput.cast();
        return super.getCapability(cap,side);
    }
    @Override public void invalidateCaps(){super.invalidateCaps();waterInput.invalidate();}
    @Override public void reviveCaps(){super.reviveCaps();initWaterCap();}
    @Override protected void saveAdditional(CompoundTag tag){
        super.saveAdditional(tag);
        if(kind==FacilityBlock.Kind.MED){
            tag.putInt("MedicalVanillaWater",water.stored(MedicalWaterBuffer.Quality.VANILLA));
            tag.putInt("MedicalPurifiedWater",water.stored(MedicalWaterBuffer.Quality.PURIFIED));
        }
    }
    @Override public void load(CompoundTag tag){
        super.load(tag);
        if(kind==FacilityBlock.Kind.MED){
            water.restore(MedicalWaterBuffer.Quality.VANILLA,tag.getInt("MedicalVanillaWater"));
            water.restore(MedicalWaterBuffer.Quality.PURIFIED,tag.getInt("MedicalPurifiedWater"));
        }
    }
    public static void serverTick(Level level,BlockPos pos,BlockState state,FacilityBlockEntity entity){
        PoweredFacilityBlockEntity.serverTick(level,pos,state,entity);
        if(!entity.waterServer()||entity.medicalWater()>=MedicalWaterBuffer.CAPACITY
                ||MedicalWater.acceptedFluid()==Fluids.EMPTY)return;
        // No scan: six loaded neighbors, no world sources, at most 250 mB per tick.
        int remaining=250;
        for(Direction side:Direction.values()){
            var quality=MedicalWater.quality();
            int room=entity.water.receive(quality,remaining,true);
            if(room<=0)break;
            BlockPos neighbor=pos.relative(side);
            if(!level.hasChunkAt(neighbor))continue;
            BlockEntity source=level.getBlockEntity(neighbor);
            if(source==null||source.isRemoved())continue;
            IFluidHandler handler=source.getCapability(ForgeCapabilities.FLUID_HANDLER,side.getOpposite()).orElse(null);
            if(handler==null)continue;
            var requested=new FluidStack(MedicalWater.acceptedFluid(),room);
            FluidStack simulated=handler.drain(requested,IFluidHandler.FluidAction.SIMULATE);
            if(!MedicalWater.accepts(simulated)||simulated.getAmount()>room)continue;
            // Recheck after calling a foreign handler before making an actual withdrawal.
            int allowed=entity.water.receive(quality,simulated.getAmount(),true);
            if(allowed<=0)continue;
            FluidStack drained=handler.drain(new FluidStack(MedicalWater.acceptedFluid(),allowed),IFluidHandler.FluidAction.EXECUTE);
            if(!MedicalWater.accepts(drained))continue;
            int received=entity.water.receive(quality,Math.min(allowed,drained.getAmount()),false);
            if(received>0){entity.setChanged();remaining-=received;}
        }
    }

    @Override public Component getDisplayName() {
        return Component.translatable(kind == FacilityBlock.Kind.MED ?
                "block.dmzhideout.med_station" : "block.dmzhideout.trading_center");
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return kind == FacilityBlock.Kind.MED ? new MedMenu(id, inv, getBlockPos()) :
                new TradeMenu(id, inv, getBlockPos());
    }
}
