package dev.dmzhideout.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fml.ModList;

/**
 * Hideout-owned workbench. Loot is OPTIONAL: no hard JVM reference to dmzloot.
 * The Loot API alone handles all disassembly, repair, inventory validation.
 */
public final class SalvageWorkbenchBlock extends Block {
    public SalvageWorkbenchBlock(BlockBehaviour.Properties properties){
        super(properties);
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
