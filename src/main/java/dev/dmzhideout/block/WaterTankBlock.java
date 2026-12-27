package dev.dmzhideout.block;

import dev.dmzhideout.api.HideoutApi;
import dev.dmzhideout.water.WaterBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;

public final class WaterTankBlock extends BaseEntityBlock {
    public WaterTankBlock(Properties properties){super(properties);}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override public PushReaction getPistonPushReaction(BlockState state){return PushReaction.BLOCK;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new WaterTankBlockEntity(pos,state);}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer sp)||sp instanceof FakePlayer||sp.isSpectator()||!sp.isAlive())return InteractionResult.CONSUME;
        if(!HideoutApi.canModify(sp,pos)){
            sp.displayClientMessage(Component.translatable("message.dmzhideout.power.denied"),true);
            return InteractionResult.CONSUME;
        }
        if(!(level.getBlockEntity(pos) instanceof WaterTankBlockEntity tank))return InteractionResult.CONSUME;
        ItemStack held=sp.getItemInHand(hand);
        if(!sp.isShiftKeyDown()&&(held.is(Items.WATER_BUCKET)||held.is(Items.BUCKET))){
            boolean deposit=held.is(Items.WATER_BUCKET);
            if(!tank.bucket(deposit)){
                sp.displayClientMessage(Component.translatable(deposit?"message.dmzhideout.water.full":"message.dmzhideout.water.empty"),true);
                return InteractionResult.CONSUME;
            }
            sp.setItemInHand(hand,ItemUtils.createFilledResult(held,sp,new ItemStack(deposit?Items.BUCKET:Items.WATER_BUCKET)));
        }
        sp.displayClientMessage(Component.translatable("message.dmzhideout.water.status",tank.stored(),WaterBuffer.CAPACITY),true);
        return InteractionResult.CONSUME;
    }
}
