package dev.dmzhideout.qa;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.zone.CoreOwnership;
import dev.dmzhideout.zone.SafeZoneSavedData;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemStackHandler;

/** Opt-in dedicated-console checks using detached fixtures, never live world storage. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HideoutServerDataSmoke {
    private HideoutServerDataSmoke() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        if(!Boolean.getBoolean("dmzhideout.serverSmoke"))return;
        event.getDispatcher().register(Commands.literal("dmzhideout_ci_data_smoke")
                .requires(s->s.hasPermission(4)&&s.getEntity()==null&&s.getServer().isDedicatedServer())
                .executes(ctx->{
                    try {
                        run(ctx.getSource().getLevel());
                        HideoutInfrastructureSmoke.seed(ctx.getSource().getLevel());
                        ctx.getSource().sendSuccess(()->Component.literal(
                                "HIDEOUT_SERVER_DATA_SMOKE_PASS zones owners stash legacy_nbt infrastructure"),false);
                        return 1;
                    }catch(RuntimeException|LinkageError ex){
                        LogUtils.getLogger().error("HIDEOUT_SERVER_DATA_SMOKE_FAIL",ex);
                        ctx.getSource().sendFailure(Component.literal("HIDEOUT_SERVER_DATA_SMOKE_FAIL"));
                        return 0;
                    }
                }));
    }
    private static void require(boolean ok,String detail){if(!ok)throw new IllegalStateException(detail);}
    private static void run(ServerLevel level){
        if(Boolean.getBoolean("dmzhideout.integrationSmoke")){
            for(String id:java.util.List.of("dmzpda","dmzhealth","dmzinventory","dmztraders","dmzloot"))
                require(dev.dmzhideout.compat.HealthModIdentity.isLoaded(id),"missing dependency "+id);
            require(dev.dmzhideout.med.MedRecipes.snapshot().size()>=10,"medical recipe registry");
            require(dev.dmzhideout.compat.TradingCompat.traderExists("dmztraders:field_medic"),"trader registry");
        }
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        var owner=FakePlayerFactory.get(level,new GameProfile(a,"[HideoutQA-A]"));
        var outsider=FakePlayerFactory.get(level,new GameProfile(b,"[HideoutQA-B]"));
        String key=CoreOwnership.personalKey(a),other=CoreOwnership.personalKey(b);
        BlockPos pos=new BlockPos(10000,64,10000);
        CompoundTag old=new CompoundTag(),row=new CompoundTag();
        ListTag rows=new ListTag();
        row.putString("Owner",key);
        row.putString("Dimension",level.dimension().location().toString());
        row.putInt("X",pos.getX());row.putInt("Y",pos.getY());row.putInt("Z",pos.getZ());
        rows.add(row);old.put("Zones",rows);
        var zones=SafeZoneSavedData.load(old);
        var zone=zones.at(level,pos);
        require(zone!=null&&zone.size().tier()==1,"legacy zone migration");
        require(zones.isOwner(owner,zone)&&!zones.isOwner(outsider,zone),"core owner isolation");
        require(!zones.canClaim(level,pos,other),"foreign overlap");
        require(zones.canClaim(level,pos,key),"owner relocation policy");
        require(CoreOwnership.owns(key,"team:qa","team:qa")&&!CoreOwnership.owns(other,other,"team:qa"),"team policy");
        var next=zone.size().next(1,1);
        if(next!=null) {
            require(zones.expand(level,pos,key,zone.size(),next),"core expansion");
            require(!zones.expand(level,pos,key,zone.size(),next),"stale expansion");
        }
        BlockPos relocated=pos.offset(400,0,0);
        require(zones.canClaim(level,relocated,key),"relocation preflight");
        zones.claim(level,relocated,key);
        require(zones.coreAt(level,pos)==null&&zones.coreAt(level,relocated)!=null,"one active core");
        var restored=SafeZoneSavedData.load(zones.save(new CompoundTag()));
        require(restored.activeZones().equals(zones.activeZones()),"zone NBT roundtrip");
        restored.unregister(level,pos);
        require(restored.coreAt(level,relocated)!=null,"old core removal");
        restored.unregister(level,relocated);
        require(restored.activeZones().isEmpty(),"active core removal");

        var state=HideoutBlocks.STASH.get().defaultBlockState();
        var stash=new StashBlockEntity(pos,state);
        stash.establishOwner(owner);
        require(stash.canAccess(owner)&&!stash.canAccess(outsider),"private stash access");
        var stack=new ItemStack(Items.IRON_INGOT,12);
        stack.getOrCreateTag().putString("qa","retain");
        require(stash.insert(stack,true).isEmpty()&&stash.isEmpty(),"simulation non-mutating");
        require(stash.insert(stack,false).isEmpty()&&stack.getCount()==12,"insert copies caller");
        require(stash.toggleLock(owner,0)&&!stash.toggleLock(outsider,0),"lock authorization");
        require(stash.countMatching(s->s.is(Items.IRON_INGOT))==0,"locked excluded");
        require(!stash.extractMatching(s->s.is(Items.IRON_INGOT),1),"locked extraction");
        require(stash.toggleLock(owner,0),"unlock");
        require(!stash.extractMatching(s->s.is(Items.IRON_INGOT),13),"insufficient extraction");
        require(stash.countMatching(s->s.is(Items.IRON_INGOT))==12,"failed debit unchanged");
        require(stash.extractMatching(s->s.is(Items.IRON_INGOT),5),"exact debit");
        require(stash.countMatching(s->s.is(Items.IRON_INGOT))==7,"debit conservation");
        require(stash.toggleLock(owner,0),"persist lock");
        var copy=new StashBlockEntity(pos,state);
        copy.load(stash.saveWithoutMetadata());
        require(copy.isOwner(owner)&&!copy.canAccess(outsider)&&copy.isLocked(0),"stash ownership lock NBT");
        require(ItemStack.matches(stash.storage().getStackInSlot(0),copy.storage().getStackInSlot(0)),"stack NBT roundtrip");
        // Simulate a legacy handler of 270 slots and no Tier field.
        var legacyHandler=new ItemStackHandler(270);
        legacyHandler.setStackInSlot(269,stack.copy());
        CompoundTag legacy=new CompoundTag();
        legacy.putUUID("Owner",a);legacy.put("Items",legacyHandler.serializeNBT());
        legacy.putIntArray("Locked",new int[]{269});
        copy.load(legacy);
        require(copy.tier()==1&&copy.capacity()==270&&copy.storage().getSlots()==StashBlockEntity.MAX_SLOTS,"legacy backing capacity");
        require(copy.isLocked(269)&&ItemStack.matches(stack,copy.storage().getStackInSlot(269)),"legacy last cell retention");
        require(copy.storage().getStackInSlot(0).isEmpty(),"no stale stacks on reload");
        // Full stash must reject insertion without changing a single stored stack.
        var full=new StashBlockEntity(pos,state);
        for(int i=0;i<full.capacity();i++)full.storage().setStackInSlot(i,new ItemStack(Items.COBBLESTONE,64));
        var before=full.saveWithoutMetadata();
        require(full.insert(stack,false).getCount()==12,"full remainder");
        require(before.equals(full.saveWithoutMetadata()),"full stash unchanged");
    }
}
