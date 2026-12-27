package dev.dmzhideout.block;

import dev.dmzhideout.water.WaterBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/** Water only. Top/sides accept water; bottom supplies adjacent pipes.
 * No autonomous pump or world-fluid source; queries never force-load chunks. */
public final class WaterTankBlockEntity extends BlockEntity {
    private final WaterBuffer water=new WaterBuffer();
    private LazyOptional<IFluidHandler> input,output,readOnly;
    public WaterTankBlockEntity(BlockPos pos,BlockState state){
        super(HideoutBlocks.WATER_TANK_ENTITY.get(),pos,state);initCaps();
    }
    private void initCaps(){
        input=LazyOptional.of(()->new Port(true,false));
        output=LazyOptional.of(()->new Port(false,true));
        readOnly=LazyOptional.of(()->new Port(false,false));
    }
    private boolean serverThread(){
        return !isRemoved()&&level instanceof ServerLevel server&&server.getServer().isSameThread();
    }
    public int stored(){return water.stored();}
    public boolean bucket(boolean deposit){
        if(!serverThread()||!water.bucket(deposit))return false;
        setChanged();return true;
    }
    private final class Port implements IFluidHandler {
        private final boolean in,out;
        private Port(boolean in,boolean out){this.in=in;this.out=out;}
        @Override public int getTanks(){return 1;}
        @Override public FluidStack getFluidInTank(int tank){
            return tank==0&&stored()>0?new FluidStack(Fluids.WATER,stored()):FluidStack.EMPTY;
        }
        @Override public int getTankCapacity(int tank){return tank==0?WaterBuffer.CAPACITY:0;}
        @Override public boolean isFluidValid(int tank,FluidStack stack){
            return tank==0&&!stack.isEmpty()&&stack.getFluid()==Fluids.WATER&&!stack.hasTag();
        }
        @Override public int fill(FluidStack resource,FluidAction action){
            if(!in||!serverThread()||!isFluidValid(0,resource))return 0;
            int n=water.fill(resource.getAmount(),action.simulate());
            if(action.execute()&&n>0)setChanged();
            return n;
        }
        @Override public FluidStack drain(FluidStack resource,FluidAction action){
            if(!isFluidValid(0,resource))return FluidStack.EMPTY;
            return drain(resource.getAmount(),action);
        }
        @Override public FluidStack drain(int maxDrain,FluidAction action){
            if(!out||!serverThread())return FluidStack.EMPTY;
            int n=water.drain(maxDrain,action.simulate());
            if(action.execute()&&n>0)setChanged();
            return n>0?new FluidStack(Fluids.WATER,n):FluidStack.EMPTY;
        }
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
        if(cap==ForgeCapabilities.FLUID_HANDLER&&!isRemoved())
            return (side==null?readOnly:side==Direction.DOWN?output:input).cast();
        return super.getCapability(cap,side);
    }
    @Override public void invalidateCaps(){
        super.invalidateCaps();input.invalidate();output.invalidate();readOnly.invalidate();
    }
    @Override public void reviveCaps(){super.reviveCaps();initCaps();}
    @Override protected void saveAdditional(CompoundTag tag){super.saveAdditional(tag);tag.putInt("StoredWater",stored());}
    @Override public void load(CompoundTag tag){super.load(tag);water.restore(tag.getInt("StoredWater"));}
}
