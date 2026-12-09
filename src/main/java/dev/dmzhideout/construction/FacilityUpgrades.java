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
        var identity=data.identity(pos,id);
        int current=data.tier(pos,id);
        if(expectedTier!=0 && current!=expectedTier) { message(player,"stale"); return; }
        if(current>=FacilityLevelRules.MAX) { message(player,"maximum"); return; }
        var definition=FacilityUpgradeDefinitions.get(id,current);
        if(definition==null) { message(player,"no_recipe"); return; }
        var zones=SafeZoneSavedData.of(level);
        var zone=zones.at(level,pos);
        if(!zones.isOwner(player,zone) || zone.size().tier()<definition.minimumCoreTier()) {
            message(player,"core",definition.minimumCoreTier()); return;
        }
        // Each inventory slot is represented exactly once, including the offhand marker.
        var inventory=player.getInventory();
        List<ItemStack> before=new ArrayList<>();
        inventory.items.forEach(s->before.add(s.copy()));
        before.add(player.getOffhandItem().copy());
        boolean creative=player.getAbilities().instabuild;
        int[] deduction=new int[before.size()];
        for(var material:definition.materials()) {
            int[] plan=FacilityUpgradeRules.plan(counts(before,material.item()),creative?0:material.count());
            if(plan==null) { quote(player,definition,current+1); return; }
            if(!FacilityUpgradeRules.mergeDeduction(deduction,plan,before.stream().map(ItemStack::getCount).toList())) {
                message(player,"denied"); return;
            }
        }
        List<ItemStack> after=new ArrayList<>();
        for(int i=0;i<before.size();i++) {
            ItemStack stack=before.get(i).copy();
            stack.shrink(deduction[i]);
            after.add(stack.isEmpty()?ItemStack.EMPTY:stack);
        }
        // Only touched slots are modified; preserve other stacks and their capabilities.
        if(!creative && !unchanged(player,before,deduction)) { message(player,"stale"); return; }
        // Server thread is the transaction boundary. Roll back touched slots if CAS refuses.
        try {
            if(!creative) apply(player,after,deduction);
            if(!data.advance(pos,id,identity,current,current+1,zone.size().tier())) {
                if(!creative) apply(player,before,deduction);
                message(player,"denied"); return;
            }
        } catch(RuntimeException failure) {
            if(!creative) apply(player,before,deduction);
            com.mojang.logging.LogUtils.getLogger().error("Facility upgrade transaction failed at {}",pos,failure);
            message(player,"denied"); return;
        }
        message(player,"success",current+1);
    }

    private static List<Integer> counts(List<ItemStack> stacks,Item item) {
        return stacks.stream().map(s->s.is(item)?s.getCount():0).toList();
    }

    private static boolean unchanged(ServerPlayer player,List<ItemStack> before,int[] deduction) {
        var inv=player.getInventory();
        for(int i=0;i<inv.items.size();i++)
            if(deduction[i]>0 && !ItemStack.matches(inv.items.get(i),before.get(i))) return false;
        int off=before.size()-1;
        return deduction[off]==0 || ItemStack.matches(player.getOffhandItem(),before.get(off));
    }

    private static void apply(ServerPlayer player,List<ItemStack> stacks,int[] deduction) {
        var inv=player.getInventory();
        for(int i=0;i<inv.items.size();i++)
            if(deduction[i]>0) inv.items.set(i,stacks.get(i).copy());
        int off=stacks.size()-1;
        if(deduction[off]>0)
            player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,stacks.get(off).copy());
        inv.setChanged();
    }

    static void report(ServerPlayer player,BlockPos pos) {
        var info=FacilityLevels.inspect(player,pos);
        if(info==null || !info.enrolled()) return;
        var id=ForgeRegistries.BLOCKS.getKey(player.serverLevel().getBlockState(pos).getBlock());
        if(id==null || !FacilityLevelRules.managedLevel(id.getPath())) return;
        var definition=FacilityUpgradeDefinitions.get(id,info.tier());
        if(definition!=null) {
            quote(player,definition,info.tier()+1);
            player.sendSystemMessage(Component.translatable("message.dmzhideout.upgrade.open_hint"));
        } else if(info.tier()<FacilityLevelRules.MAX) message(player,"no_recipe");
    }

    private static void quote(ServerPlayer player,FacilityUpgradeDefinitions.Definition definition,int next) {
        var line=Component.translatable("message.dmzhideout.upgrade.data_quote",next,definition.minimumCoreTier());
        for(var material:definition.materials())
            line.append("  ").append(material.item().getDescription()).append(" ×"+material.count());
        player.sendSystemMessage(line);
    }

    private static void message(ServerPlayer player,String key,Object...args) {
        player.displayClientMessage(Component.translatable("message.dmzhideout.upgrade."+key,args),true);
    }
}
