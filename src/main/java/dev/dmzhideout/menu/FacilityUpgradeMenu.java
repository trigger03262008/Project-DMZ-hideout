package dev.dmzhideout.menu;

import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.construction.*;
import dev.dmzhideout.zone.SafeZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;

/** Slotless screen with authoritative quotes. Vanilla menu-button packets carry expected tier only. */
public final class FacilityUpgradeMenu extends AbstractContainerMenu {
    private final Inventory inv;
    private final BlockPos pos;
    private final ServerLevel openedLevel;
    private final Block openedBlock;
    private final long openedRevision;
    private final java.util.UUID openedIdentity;
    private static final int MATERIALS=FacilityUpgradeDefinitions.MAX_MATERIALS, START=7;
    private final SimpleContainerData data=new SimpleContainerData(START+4*MATERIALS);

    public FacilityUpgradeMenu(int id,Inventory inv,FriendlyByteBuf buf) { this(id,inv,buf.readBlockPos()); }
    public FacilityUpgradeMenu(int id,Inventory inv,BlockPos pos) {
        super(HideoutBlocks.UPGRADE_MENU.get(),id);
        this.inv=inv;
        this.pos=pos.immutable();
        openedLevel=inv.player instanceof ServerPlayer sp ? sp.serverLevel() : null;
        openedBlock=inv.player.level().getBlockState(pos).getBlock();
        openedRevision=FacilityUpgradeDefinitions.revision();
        openedIdentity=openedLevel==null?null:FacilityConstructionData.of(openedLevel).identity(pos,ForgeRegistries.BLOCKS.getKey(openedBlock));
        addDataSlots(data);
        if(inv.player instanceof ServerPlayer sp) refresh(sp);
    }

    public static boolean open(ServerPlayer player,BlockPos pos) {
        if(!player.getMainHandItem().is(HideoutBlocks.CONSTRUCTION_HAMMER.get())
                || player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64
                || !player.serverLevel().hasChunkAt(pos)) return false;
        var info=FacilityLevels.inspect(player,pos);
        var block=player.serverLevel().getBlockState(pos).getBlock();
        var id=ForgeRegistries.BLOCKS.getKey(block);
        if(info==null || !info.enrolled() || id==null || !FacilityLevelRules.managedLevel(id.getPath())) return false;
        NetworkHooks.openScreen(player,new SimpleMenuProvider(
                (window,inventory,who)->new FacilityUpgradeMenu(window,inventory,pos),
                Component.translatable("screen.dmzhideout.upgrade.title",block.getName())),pos);
        return true;
    }

    private int count(Item item) {
        int n=inv.player.getOffhandItem().is(item)?inv.player.getOffhandItem().getCount():0;
        for(ItemStack stack:inv.items) if(stack.is(item)) n+=stack.getCount();
        return Math.min(32767,n);
    }

    private void refresh(ServerPlayer player) {
        var info=FacilityLevels.inspect(player,pos);
        if(info==null) { data.set(3,UpgradePanelRules.OFFLINE); return; }
        var id=ForgeRegistries.BLOCKS.getKey(openedBlock);
        if(id==null)return;
        var zones=SafeZoneSavedData.of(player.serverLevel());
        var zone=zones.at(player.serverLevel(),pos);
        int core=zones.isOwner(player,zone)?zone.size().tier():0;
        var definition=FacilityUpgradeDefinitions.get(id,info.tier());
        boolean creative=player.getAbilities().instabuild;
        data.set(0,info.tier());data.set(1,info.maxTier());data.set(2,core);
        data.set(4,creative?1:0);data.set(5,definition==null?0:definition.minimumCoreTier());
        int size=definition==null?0:definition.materials().size();
        data.set(6,size);
        boolean sufficient=true;
        for(int i=0;i<MATERIALS;i++){
            int at=START+4*i;
            if(i>=size){for(int j=0;j<4;j++)data.set(at+j,0);continue;}
            var material=definition.materials().get(i);
            int itemId=Item.getId(material.item()),owned=count(material.item());
            data.set(at,itemId&65535);data.set(at+1,(itemId>>>16)&65535);
            data.set(at+2,owned);data.set(at+3,material.count());
            sufficient &= owned>=material.count();
        }
        data.set(3,UpgradePanelRules.dataReason(info.tier(),info.maxTier(),
                info.status()==FacilityLifecycle.Status.ACTIVE,core,requiredCore(),definition!=null,sufficient,creative));
    }

    public int tier(){return data.get(0);}
    public int maxTier(){return data.get(1);}
    public int core(){return data.get(2);}
    public int reason(){return data.get(3);}
    public boolean creative(){return data.get(4)!=0;}
    public int requiredCore(){return data.get(5);}
    public int materialCount(){return Math.max(0,Math.min(MATERIALS,data.get(6)));}
    public Item material(int i){int at=START+4*i;return Item.byId((data.get(at)&65535)|((data.get(at+1)&65535)<<16));}
    public int owned(int i){return data.get(START+4*i+2);}
    public int required(int i){return data.get(START+4*i+3);}

    @Override public boolean stillValid(Player player) {
        if(!(player instanceof ServerPlayer sp)) return true;
        if(openedRevision!=FacilityUpgradeDefinitions.revision() || sp.serverLevel()!=openedLevel || !sp.getMainHandItem().is(HideoutBlocks.CONSTRUCTION_HAMMER.get())
                || !openedLevel.hasChunkAt(pos) || sp.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64
                || !openedLevel.getBlockState(pos).is(openedBlock)) return false;
        var info=FacilityLevels.inspect(sp,pos);
        return info!=null && info.enrolled() && UpgradePanelRules.sameEnrollment(openedIdentity,
                FacilityConstructionData.of(openedLevel).identity(pos,ForgeRegistries.BLOCKS.getKey(openedBlock)));
    }

    @Override public void broadcastChanges() {
        if(inv.player instanceof ServerPlayer sp && stillValid(sp)) refresh(sp);
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player,int expectedTier) {
        if(!(player instanceof ServerPlayer sp) || sp.containerMenu!=this || !stillValid(sp)) return false;
        refresh(sp);
        if(!UpgradePanelRules.accepts(reason(),tier(),expectedTier)) return false;
        FacilityUpgrades.upgrade(sp.serverLevel(),sp,pos,expectedTier);
        refresh(sp);
        broadcastChanges();
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
}
