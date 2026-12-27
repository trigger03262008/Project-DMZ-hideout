package dev.dmzhideout.block;

import dev.dmzhideout.power.PowerBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/** Generator output all faces; battery input top/sides, output bottom.
 * No force-loading or world scans. All mutations are server-thread only. */
public final class PowerBlockEntity extends BlockEntity {
    private final boolean generator;
    private final PowerBuffer buffer;
    private LazyOptional<IEnergyStorage> input,output,readOnly;

    public PowerBlockEntity(BlockPos pos,BlockState state,boolean generator){
        super(generator?HideoutBlocks.GENERATOR_ENTITY.get():HideoutBlocks.BATTERY_ENTITY.get(),pos,state);
        this.generator=generator;
        this.buffer=new PowerBuffer(generator);
        initCaps();
    }
    private void initCaps(){
        input=LazyOptional.of(()->new Port(true,false));
        output=LazyOptional.of(()->new Port(false,true));
        readOnly=LazyOptional.of(()->new Port(false,false));
    }
    private boolean serverThread(){
        return !isRemoved()&&level instanceof ServerLevel server&&server.getServer().isSameThread();
    }
    public boolean isGenerator(){return generator;}
    public int energy(){return buffer.energy();}
    public int capacity(){return buffer.capacity();}
    public int fuelTicks(){return buffer.fuelTicks();}
    public boolean addFuel(int ticks){
        if(!generator||!serverThread()||!buffer.addFuel(ticks))return false;
        setChanged();return true;
    }
    private final class Port implements IEnergyStorage {
        private final boolean in,out;
        Port(boolean in,boolean out){this.in=in;this.out=out;}
        public int receiveEnergy(int max,boolean simulate){
            if(!canReceive()||!serverThread())return 0;
            int n=buffer.receive(max,simulate,level.getGameTime());
            if(!simulate&&n>0)setChanged();
            return n;
        }
        public int extractEnergy(int max,boolean simulate){
            if(!canExtract()||!serverThread())return 0;
            int n=buffer.extract(max,simulate,level.getGameTime());
            if(!simulate&&n>0)setChanged();
            return n;
        }
        public int getEnergyStored(){return energy();}
        public int getMaxEnergyStored(){return capacity();}
        public boolean canExtract(){return out&&!isRemoved();}
        public boolean canReceive(){return in&&!generator&&!isRemoved();}
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
        if(cap==ForgeCapabilities.ENERGY&&!isRemoved()){
            if(side==null)return readOnly.cast();
            return (generator||side==Direction.DOWN?output:input).cast();
        }
        return super.getCapability(cap,side);
    }
    @Override public void invalidateCaps(){
        super.invalidateCaps();
        input.invalidate();output.invalidate();readOnly.invalidate();
    }
    @Override public void reviveCaps(){
        super.reviveCaps();initCaps();
    }
    @Override protected void saveAdditional(CompoundTag tag){
        super.saveAdditional(tag);
        tag.putInt("Energy",buffer.energy());
        if(generator)tag.putInt("FuelTicks",buffer.fuelTicks());
    }
    @Override public void load(CompoundTag tag){
        super.load(tag);
        buffer.restore(tag.getInt("Energy"),generator?tag.getInt("FuelTicks"):0);
    }
    public static void serverTick(net.minecraft.world.level.Level level,BlockPos pos,BlockState state,PowerBlockEntity entity){
        if(!entity.serverThread())return;
        if(entity.generator&&entity.buffer.generate())entity.setChanged();
        // A battery can charge from adjacent output ports. Every input and
        // output path shares a separate 80 FE/t budget, including automation.
        if(!entity.generator){
            for(Direction side:Direction.values()){
                if(side==Direction.DOWN)continue;
                int room=entity.buffer.receive(PowerBuffer.TRANSFER,true,level.getGameTime());
                if(room<=0)break;
                BlockPos neighbor=pos.relative(side);
                if(!level.hasChunkAt(neighbor))continue;
                BlockEntity source=level.getBlockEntity(neighbor);
                if(source==null||source.isRemoved())continue;
                var cap=source.getCapability(ForgeCapabilities.ENERGY,side.getOpposite());
                IEnergyStorage port=cap.orElse(null);
                if(port==null||!port.canExtract())continue;
                int extracted=port.extractEnergy(room,false);
                if(extracted>0){
                    entity.buffer.receive(Math.min(room,extracted),false,level.getGameTime());
                    entity.setChanged();
                }
            }
        }
        // Push to passive Forge Energy receivers as well as exposing extraction.
        // Rotate generator priority so the same neighbor cannot starve others.
        Direction[] faces=Direction.values();
        int start=Math.floorMod(level.getGameTime(),faces.length);
        for(int i=0;i<(entity.generator?faces.length:1);i++){
            Direction side=entity.generator?faces[(start+i)%faces.length]:Direction.DOWN;
            int available=entity.buffer.extract(PowerBuffer.TRANSFER,true,level.getGameTime());
            if(available<=0)break;
            BlockPos neighbor=pos.relative(side);
            if(!level.hasChunkAt(neighbor))continue;
            BlockEntity target=level.getBlockEntity(neighbor);
            if(target==null||target.isRemoved())continue;
            IEnergyStorage port=target.getCapability(ForgeCapabilities.ENERGY,side.getOpposite()).orElse(null);
            if(port==null||!port.canReceive())continue;
            int wanted=Math.max(0,Math.min(available,port.receiveEnergy(available,true)));
            if(wanted==0)continue;
            int sent=entity.buffer.extract(wanted,false,level.getGameTime());
            if(sent==0)continue;
            entity.setChanged();
            // Debit first: even a re-entrant receiver cannot duplicate power.
            int accepted=Math.max(0,Math.min(sent,port.receiveEnergy(sent,false)));
            entity.buffer.refundOutput(sent-accepted,level.getGameTime());
        }
    }
}
