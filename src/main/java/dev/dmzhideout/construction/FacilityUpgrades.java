package dev.dmzhideout.construction;

import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.zone.SafeZoneSavedData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

/** Server-thread transaction. No new network messages, no Stash or mod dependency. */
public final class FacilityUpgrades {
    private FacilityUpgrades() {}

    public static Item secondary(String path) {
        return switch(path) {
            case "med_station" -> Items.COPPER_INGOT;
            case "trading_center" -> Items.REDSTONE;
            case "salvage_workbench" -> Items.COAL;
            default -> null;
        };
    }

    static void handleSneakUse(ServerLevel level,ServerPlayer player,BlockPos pos) {
        // Without the explicit iron marker retain the existing registration gesture.
        if(!player.getOffhandItem().is(Items.IRON_INGOT)) {
            if (!dev.dmzhideout.menu.FacilityUpgradeMenu.open(player,pos))
                FacilityRegistration.register(level,player,pos);
            return;
        }
        upgrade(level,player,pos,0);
    }

    public static void upgrade(ServerLevel level,ServerPlayer player,BlockPos pos,int expectedTier) {
        if(player.serverLevel()!=level || player instanceof FakePlayer || player.isSpectator() || !player.isAlive()
                || !player.getMainHandItem().is(HideoutBlocks.CONSTRUCTION_HAMMER.get())
                || !level.hasChunkAt(pos) || player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64) {
            message(player,"denied"); return;
        }
        var state=level.getBlockState(pos);
        if(!ConstructionCheck.isFacility(state)) { message(player,"denied"); return; }
        ResourceLocation id=ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if(id==null || !FacilityLevelRules.managedLevel(id.getPath())) {
            message(player,"unsupported"); return;
        }
        var data=FacilityConstructionData.of(level);
        if(!data.matches(pos,id)) { message(player,"unregistered"); return; }
        if(FacilityOperation.status(level,pos,player)!=FacilityLifecycle.Status.ACTIVE) {
            message(player,"denied"); return;
        }
        int current=data.tier(pos,id);
        if(expectedTier!=0 && current!=expectedTier) { message(player,"stale"); return; }
        var cost=FacilityUpgradeRules.cost(id.getPath(),current);
        if(cost==null) { message(player,"maximum"); return; }
        var zones=SafeZoneSavedData.of(level);
        var zone=zones.at(level,pos);
        if(!zones.isOwner(player,zone) || !FacilityLevelRules.canAdvance(current,current,current+1,zone.size().tier())) {
            message(player,"core",current+1); return;
        }
        // Each inventory slot is represented exactly once, including the offhand marker.
        var inventory=player.getInventory();
        List<ItemStack> before=new ArrayList<>();
        inventory.items.forEach(s->before.add(s.copy()));
        before.add(player.getOffhandItem().copy());
        Item material=secondary(id.getPath());
        boolean creative=player.getAbilities().instabuild;
        int[] iron=FacilityUpgradeRules.plan(counts(before,Items.IRON_INGOT),creative?0:cost.iron());
        int[] extra=FacilityUpgradeRules.plan(counts(before,material),creative?0:cost.secondary());
        if(iron==null || extra==null) { quote(player,cost,material,current+1); return; }
        List<ItemStack> after=new ArrayList<>();
        for(int i=0;i<before.size();i++) {
            ItemStack stack=before.get(i).copy();
            stack.shrink(iron[i]+extra[i]);
            after.add(stack.isEmpty()?ItemStack.EMPTY:stack);
        }
        // Server thread is the transaction boundary. Roll back slots if CAS refuses.
        try {
            if(!creative) apply(player,after);
            if(!data.advance(pos,id,current,current+1,zone.size().tier())) {
                if(!creative) apply(player,before);
                message(player,"denied"); return;
            }
        } catch(RuntimeException failure) {
            if(!creative) apply(player,before);
            com.mojang.logging.LogUtils.getLogger().error("Facility upgrade transaction failed at {}",pos,failure);
            message(player,"denied"); return;
        }
        message(player,"success",current+1);
    }

    private static List<Integer> counts(List<ItemStack> stacks,Item item) {
        return stacks.stream().map(s->s.is(item)?s.getCount():0).toList();
    }

    private static void apply(ServerPlayer player,List<ItemStack> stacks) {
        var inv=player.getInventory();
        for(int i=0;i<inv.items.size();i++) inv.items.set(i,stacks.get(i).copy());
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,stacks.get(stacks.size()-1).copy());
        inv.setChanged();
    }

    static void report(ServerPlayer player,BlockPos pos) {
        var info=FacilityLevels.inspect(player,pos);
        if(info==null || !info.enrolled()) return;
        var id=ForgeRegistries.BLOCKS.getKey(player.serverLevel().getBlockState(pos).getBlock());
        if(id==null) return;
        var cost=FacilityUpgradeRules.cost(id.getPath(),info.tier());
        if(cost!=null) {
            quote(player,cost,secondary(id.getPath()),info.tier()+1);
            player.sendSystemMessage(Component.translatable("message.dmzhideout.upgrade.open_hint"));
        }
    }

    private static void quote(ServerPlayer player,FacilityUpgradeRules.Cost cost,Item material,int next) {
        player.sendSystemMessage(Component.translatable("message.dmzhideout.upgrade.quote",
                next,cost.iron(),material.getDescription(),cost.secondary(),next));
    }

    private static void message(ServerPlayer player,String key,Object...args) {
        player.displayClientMessage(Component.translatable("message.dmzhideout.upgrade."+key,args),true);
    }
}
