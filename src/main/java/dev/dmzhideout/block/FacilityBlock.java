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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

/** Shared block class for the 3 workbench-style facilities. */
public final class FacilityBlock extends BaseEntityBlock {
    public enum Kind { STASH, MED, TRADE }
    private final Kind kind;

    public FacilityBlock(Kind kind, BlockBehaviour.Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level,BlockState state,net.minecraft.world.level.block.entity.BlockEntityType<T> type){
        return level.isClientSide||kind!=Kind.MED?null:createTickerHelper(type,HideoutBlocks.MED_ENTITY.get(),
                FacilityBlockEntity::serverTick);
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch (kind) {
            case STASH -> new StashBlockEntity(pos, state);
            case MED, TRADE -> new FacilityBlockEntity(pos, state, kind);
        };
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof ServerPlayer player
                && level.getBlockEntity(pos) instanceof StashBlockEntity stash)
            stash.establishOwner(player);
    }

    @Override public void onRemove(BlockState oldState, Level level, BlockPos pos,
                                   BlockState newState, boolean moving) {
        if(!oldState.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server)
            dev.dmzhideout.construction.ConstructionEvents.removed(server,pos,oldState.getBlock());
        super.onRemove(oldState,level,pos,newState,moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        boolean operational=dev.dmzhideout.construction.FacilityOperation.canOperate(sp,pos);
        // Direct Stash access remains available for recovery, subject to original ownership.
        if(!operational && kind!=Kind.STASH) {
            dev.dmzhideout.construction.FacilityOperation.warn(sp);
            return InteractionResult.CONSUME;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof StashBlockEntity stash) {
            if (!stash.canAccess(sp)) {
                sp.displayClientMessage(Component.literal("Stash: 権限がありません"), true);
                return InteractionResult.CONSUME;
            }
            if(!operational) dev.dmzhideout.construction.FacilityOperation.warn(sp);
            NetworkHooks.openScreen(sp, stash, pos);
        } else if (entity instanceof FacilityBlockEntity facility) {
            if(kind==Kind.MED&&dev.dmzhideout.maintenance.FacilityService.replenish(sp,pos,sp.getItemInHand(hand),true))
                return InteractionResult.CONSUME;
            NetworkHooks.openScreen(sp, facility, pos);
            if (kind == Kind.MED) {
                dev.dmzhideout.water.MedicalResources.show(sp,facility);
                dev.dmzhideout.network.HideoutNetwork.sendRecipes(sp);
                dev.dmzhideout.network.HideoutNetwork.sendMedStock(sp,pos);
            }
        }
        return InteractionResult.CONSUME;
    }
}
