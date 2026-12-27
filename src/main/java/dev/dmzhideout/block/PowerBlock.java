package dev.dmzhideout.block;

import dev.dmzhideout.api.HideoutApi;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayer;

public final class PowerBlock extends BaseEntityBlock {
    private final boolean generator;
    public PowerBlock(boolean generator,Properties properties){super(properties);this.generator=generator;}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override public PushReaction getPistonPushReaction(BlockState state){return PushReaction.BLOCK;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new PowerBlockEntity(pos,state,generator);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        return level.isClientSide?null:createTickerHelper(type,
                generator?HideoutBlocks.GENERATOR_ENTITY.get():HideoutBlocks.BATTERY_ENTITY.get(),PowerBlockEntity::serverTick);
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer sp)||sp instanceof FakePlayer||sp.isSpectator()||!sp.isAlive())return InteractionResult.CONSUME;
        if(!HideoutApi.canModify(sp,pos)){
            sp.displayClientMessage(Component.translatable("message.dmzhideout.power.denied"),true);
            return InteractionResult.CONSUME;
        }
        if(!(level.getBlockEntity(pos) instanceof PowerBlockEntity power))return InteractionResult.CONSUME;
        var held=sp.getItemInHand(hand);
        if(generator&&!held.isEmpty()&&!sp.isShiftKeyDown()){
            int burn=ForgeHooks.getBurnTime(held,RecipeType.SMELTING);
            // Container fuels are reserved for the later fluid/fuel integration.
            if(burn<=0||held.hasCraftingRemainingItem()){
                sp.displayClientMessage(Component.translatable("message.dmzhideout.power.invalid_fuel"),true);
                return InteractionResult.CONSUME;
            }
            if(!power.addFuel(burn)){
                sp.displayClientMessage(Component.translatable("message.dmzhideout.power.full_fuel"),true);
                return InteractionResult.CONSUME;
            }
            if(!sp.getAbilities().instabuild)held.shrink(1);
        }
        sp.displayClientMessage(Component.translatable(generator?"message.dmzhideout.power.generator_status":"message.dmzhideout.power.battery_status",
                power.energy(),power.capacity(),power.fuelTicks()),true);
        return InteractionResult.CONSUME;
    }
}
