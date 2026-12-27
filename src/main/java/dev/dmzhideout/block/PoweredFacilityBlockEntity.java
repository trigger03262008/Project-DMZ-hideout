package dev.dmzhideout.block;

import dev.dmzhideout.power.FacilityEnergyBuffer;
import dev.dmzhideout.maintenance.FacilityServiceBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/** Standard Forge Energy sink, compatible with pushing cables and adjacent FE outputs. */
public class PoweredFacilityBlockEntity extends BlockEntity {
    private final boolean powered;
    private final FacilityEnergyBuffer buffer=new FacilityEnergyBuffer();
    private final FacilityServiceBuffer service=new FacilityServiceBuffer();
    private LazyOptional<IEnergyStorage> input;
    public PoweredFacilityBlockEntity(BlockEntityType<?> type,BlockPos pos,BlockState state,boolean powered){
        super(type,pos,state);this.powered=powered;initCap();
    }
    private void initCap(){
        input=LazyOptional.of(()->new IEnergyStorage(){
            public int receiveEnergy(int max,boolean simulate){
                if(!canReceive()||!serverThread())return 0;
                int n=buffer.receive(max,simulate,level.getGameTime());
                if(!simulate&&n>0)setChanged();
                return n;
            }
            public int extractEnergy(int max,boolean simulate){return 0;}
            public int getEnergyStored(){return energy();}
            public int getMaxEnergyStored(){return FacilityEnergyBuffer.CAPACITY;}
            public boolean canExtract(){return false;}
            public boolean canReceive(){return powered&&!isRemoved();}
        });
    }
    private boolean serverThread(){
        return !isRemoved()&&level instanceof ServerLevel server&&server.getServer().isSameThread();
    }
    public int energy(){return buffer.energy();}
    public FacilityEnergyBuffer.Reservation reserve(int cost){
        if(!powered||!serverThread())return null;
        var receipt=buffer.reserve(cost);
        if(receipt!=null)setChanged();
        return receipt;
    }
    public int supplies(){return service.supplies();}
    public int condition(){return service.condition();}
    public FacilityServiceBuffer.Reservation reserveService(int supplies,int wear){
        if(!powered||!serverThread())return null;
        var receipt=service.reserve(supplies,wear);
        if(receipt!=null)setChanged();
        return receipt;
    }
    public boolean replenishService(boolean maintenance){
        if(!powered||!serverThread())return false;
        boolean accepted=maintenance?service.service():service.addPack();
        if(accepted)setChanged();
        return accepted;
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
        if(cap==ForgeCapabilities.ENERGY&&powered&&!isRemoved())return input.cast();
        return super.getCapability(cap,side);
    }
    @Override public void invalidateCaps(){super.invalidateCaps();input.invalidate();}
    @Override public void reviveCaps(){super.reviveCaps();initCap();}
    @Override protected void saveAdditional(CompoundTag tag){
        super.saveAdditional(tag);
        if(powered){
            tag.putInt("FacilityEnergy",energy());
            tag.putInt("FacilitySupplies",supplies());
            tag.putInt("FacilityCondition",condition());
        }
    }
    @Override public void load(CompoundTag tag){
        super.load(tag);
        if(powered){
            buffer.restore(tag.getInt("FacilityEnergy"));
            service.restore(tag.getInt("FacilitySupplies"),tag.getInt("FacilityCondition"));
        }
    }
    public static void serverTick(net.minecraft.world.level.Level level,BlockPos pos,BlockState state,PoweredFacilityBlockEntity entity){
        if(!entity.powered||!entity.serverThread()||entity.energy()>=FacilityEnergyBuffer.CAPACITY)return;
        for(Direction side:Direction.values()){
            int room=entity.buffer.receive(FacilityEnergyBuffer.INPUT,true,level.getGameTime());
            if(room<=0)break;
            BlockPos adjacent=pos.relative(side);
            if(!level.hasChunkAt(adjacent))continue;
            BlockEntity source=level.getBlockEntity(adjacent);
            if(source==null||source.isRemoved())continue;
            IEnergyStorage port=source.getCapability(ForgeCapabilities.ENERGY,side.getOpposite()).orElse(null);
            if(port==null||!port.canExtract())continue;
            int n=Math.max(0,Math.min(room,port.extractEnergy(room,false)));
            if(n>0){entity.buffer.receive(n,false,level.getGameTime());entity.setChanged();}
        }
    }
}
