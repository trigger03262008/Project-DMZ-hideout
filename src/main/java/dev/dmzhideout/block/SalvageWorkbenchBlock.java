package dev.dmzhideout.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fml.ModList;

/**
 * Hideout-owned workbench. Loot is OPTIONAL: no hard JVM reference to dmzloot.
 * The Loot API alone handles all disassembly, repair, inventory validation.
 */
public final class SalvageWorkbenchBlock extends BaseEntityBlock {
    public SalvageWorkbenchBlock(BlockBehaviour.Properties properties){
        super(properties);
    }
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    public static PoweredFacilityBlockEntity newPoweredEntity(BlockPos pos,BlockState state){
        return new PoweredFacilityBlockEntity(HideoutBlocks.SALVAGE_POWER_ENTITY.get(),pos,state,true);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return newPoweredEntity(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        return level.isClientSide?null:createTickerHelper(type,HideoutBlocks.SALVAGE_POWER_ENTITY.get(),PoweredFacilityBlockEntity::serverTick);
    }
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState state) {
        return net.minecraft.world.level.material.PushReaction.BLOCK;
    }
    @Override public void onRemove(BlockState oldState, Level level, BlockPos pos,
                                   BlockState newState, boolean moving) {
        if(!oldState.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server)
            dev.dmzhideout.construction.ConstructionEvents.removed(server,pos,oldState.getBlock());
        super.onRemove(oldState,level,pos,newState,moving);
    }

    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,
                                          Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer server))return InteractionResult.PASS;
        if(!dev.dmzhideout.construction.FacilityOperation.canOperate(server,pos)){
            dev.dmzhideout.construction.FacilityOperation.warn(server);
            return InteractionResult.CONSUME;
        }
        if(dev.dmzhideout.maintenance.FacilityService.replenish(server,pos,server.getMainHandItem(),false))
            return InteractionResult.CONSUME;
        if(server.isShiftKeyDown()&&server.getMainHandItem().isEmpty()
                &&(dev.dmzhideout.config.HideoutConfig.REQUIRE_FACILITY_POWER.get()
                   ||dev.dmzhideout.maintenance.FacilityService.required())){
            if(level.getBlockEntity(pos) instanceof PoweredFacilityBlockEntity facility){
                var message=Component.empty();
                boolean power=dev.dmzhideout.config.HideoutConfig.REQUIRE_FACILITY_POWER.get();
                if(power)message.append(Component.translatable("message.dmzhideout.power.facility",facility.energy(),
                        dev.dmzhideout.power.FacilityEnergyBuffer.CAPACITY));
                if(dev.dmzhideout.maintenance.FacilityService.required()){
                    if(power)message.append(" | ");
                    message.append(dev.dmzhideout.maintenance.FacilityService.status(facility,false));
                }
                server.displayClientMessage(message,true);
            }
            return InteractionResult.CONSUME;
        }
        if(!ModList.get().isLoaded("dmzloot")){
            server.displayClientMessage(Component.literal(
                    "このワークベンチには Project DMZ: Loot が必要です"),true);
            return InteractionResult.CONSUME;
        }
        if(!dev.dmzhideout.compat.SalvageCompat.use(server,pos))
            server.displayClientMessage(Component.translatable("message.dmzhideout.salvage.integration_failed"),true);
        return InteractionResult.CONSUME;
    }
}
