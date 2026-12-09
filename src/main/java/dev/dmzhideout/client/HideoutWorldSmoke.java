package dev.dmzhideout.client;

import com.mojang.logging.LogUtils;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.config.HideoutConfig;
import dev.dmzhideout.construction.*;
import dev.dmzhideout.menu.*;
import dev.dmzhideout.zone.SafeZoneSavedData;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Continues the RC3 disposable world with survival transactions. No test-only bypass of costs. */
final class HideoutWorldSmoke {
    static final String PASS="HIDEOUT_WORLD_SMOKE_PASS placement=ok rollback=ok enrollment=ok paid_upgrade=ok stale=ok stash_move=ok manifest=ok";
    private final BlockPos stashPos,medPos,salvagePos;
    private final AtomicReference<Throwable> failure=new AtomicReference<>();
    private volatile boolean placed,prepared,paid,acked,saved;
    private int stage,last=-1,delay;
    private static final ResourceLocation MED=new ResourceLocation("dmzhideout","med_station"),SALVAGE=new ResourceLocation("dmzhideout","salvage_workbench");
    HideoutWorldSmoke(BlockPos stashPos,BlockPos medPos){
        this.stashPos=stashPos;this.medPos=medPos;salvagePos=medPos.offset(-2,0,2);
    }
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    private void server(Minecraft mc,Consumer<ServerPlayer> work){
        var server=mc.getSingleplayerServer();var owner=mc.player.getUUID();
        require(server!=null,"integrated server");
        server.execute(()->{
            try{var p=server.getPlayerList().getPlayer(owner);require(p!=null&&p.isAlive(),"player");work.accept(p);}
            catch(RuntimeException|LinkageError e){failure.compareAndSet(null,e);}
        });
    }
    private static BlockHitResult hit(BlockPos pos){
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false);
    }
    private static int count(ServerPlayer p,net.minecraft.world.item.Item item){
        return p.getInventory().items.stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum()
                +(p.getOffhandItem().is(item)?p.getOffhandItem().getCount():0);
    }
    private void place(ServerPlayer p){
        var level=p.serverLevel();p.setGameMode(GameType.SURVIVAL);
        require(!p.getAbilities().instabuild,"survival required");
        require(level.hasChunkAt(salvagePos)&&level.getBlockState(salvagePos).isAir(),"empty target");
        var block=HideoutBlocks.SALVAGE_WORKBENCH.get();
        var bp=ConstructionBlueprints.forFacility(block);require(bp!=null,"salvage blueprint");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.SALVAGE_WORKBENCH_ITEM.get(),2));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(HideoutBlocks.CONSTRUCTION_HAMMER.get()));
        level.setBlockAndUpdate(salvagePos.below(),Blocks.DIRT.defaultBlockState());
        // Real ItemStack.useOn invokes Forge snapshot placement/cancel handling.
        p.getMainHandItem().useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,hit(salvagePos.below())));
        require(level.getBlockState(salvagePos).isAir()&&p.getMainHandItem().getCount()==2,"canceled construction must restore item and world");
        require(FacilityConstructionData.of(level).identity(salvagePos,SALVAGE)==null,"canceled construction enrollment");
        for(var cell:bp.cells())level.setBlockAndUpdate(salvagePos.offset(cell.offset()),cell.block().defaultBlockState());
        p.getMainHandItem().useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,hit(salvagePos.below())));
        require(level.getBlockState(salvagePos).is(block)&&p.getMainHandItem().getCount()==1,"valid construction consumes exactly one");
        p.getInventory().setItem(10,p.getMainHandItem().copy());
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.CONSTRUCTION_HAMMER.get()));
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        placed=true;
    }
    private void prepare(ServerPlayer p){
        var level=p.serverLevel();
        var info=FacilityLevels.inspect(p,salvagePos);
        require(info!=null&&info.enrolled()&&info.tier()==1&&info.status()==FacilityLifecycle.Status.ACTIVE,"placement commit enrollment");
        var zone=SafeZoneSavedData.of(level).activeCore(p);require(zone!=null&&zone.size().tier()==1,"core initial");
        int cost=zone.size().cost(HideoutConfig.EXPANSION_IRON_COST.get());require(cost>0&&cost+16<=64,"default test core cost");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_INGOT,cost+16));
        var core=zone.center();var state=level.getBlockState(core);
        state.getBlock().use(state,level,core,p,InteractionHand.MAIN_HAND,hit(core));
        require(SafeZoneSavedData.of(level).activeCore(p).size().tier()==2&&count(p,Items.IRON_INGOT)==16,"paid core upgrade");
        p.getInventory().setItem(11,p.getMainHandItem().copy());
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.CONSTRUCTION_HAMMER.get()));
        p.getInventory().setItem(12,new ItemStack(Items.COPPER_INGOT,7));
        require(FacilityUpgradeMenu.open(p,medPos),"open paid upgrade");
        var menu=(FacilityUpgradeMenu)p.containerMenu;
        require(!menu.clickMenuButton(p,1)&&count(p,Items.IRON_INGOT)==16&&count(p,Items.COPPER_INGOT)==7
                &&FacilityLevels.inspect(p,medPos).tier()==1,"insufficient materials rejected without debit");
        p.getInventory().setItem(12,new ItemStack(Items.COPPER_INGOT,8));
        p.getInventory().setChanged();prepared=true;
    }
    private void verifyPaid(ServerPlayer p){
        var menu=(FacilityUpgradeMenu)p.containerMenu;
        require(FacilityLevels.inspect(p,medPos).tier()==2&&count(p,Items.IRON_INGOT)==0&&count(p,Items.COPPER_INGOT)==0,"paid upgrade exact debit");
        require(!menu.clickMenuButton(p,1)&&FacilityLevels.inspect(p,medPos).tier()==2,"stale repeat denied");
        require(p.getInventory().getItem(10).is(HideoutBlocks.SALVAGE_WORKBENCH_ITEM.get())&&p.getInventory().getItem(10).getCount()==1,"unrelated stack preserved");
        var paper=new ItemStack(Items.PAPER,6);paper.getOrCreateTag().putString("hideout_qa","rc4");
        p.getInventory().setItem(9,paper);p.getInventory().setChanged();paid=true;
    }
    private void openStash(ServerPlayer p){
        require(p.containerMenu==p.inventoryMenu,"upgrade menu closed");
        var level=p.serverLevel();var state=level.getBlockState(stashPos);
        state.getBlock().use(state,level,stashPos,p,InteractionHand.MAIN_HAND,hit(stashPos));
    }
    private void capture(ServerPlayer p){
        var level=p.serverLevel();var stash=(StashBlockEntity)level.getBlockEntity(stashPos);
        require(p.getInventory().getItem(9).isEmpty(),"source moved");
        require(stash.storage().getStackInSlot(2).is(Items.PAPER)&&stash.storage().getStackInSlot(2).getCount()==6
                &&"rc4".equals(stash.storage().getStackInSlot(2).getOrCreateTag().getString("hideout_qa")),"destination exact tagged stack");
        require(stash.storage().getStackInSlot(0).is(Items.IRON_INGOT)&&stash.storage().getStackInSlot(0).getCount()==12
                &&stash.storage().getStackInSlot(1).is(Items.COBBLESTONE)&&stash.storage().getStackInSlot(1).getCount()==8,"existing stash unchanged");
        require(stash.toggleLock(p,2),"lock transferred item");
        var data=FacilityConstructionData.of(level);var zone=SafeZoneSavedData.of(level).activeCore(p);
        CompoundTag expected=new CompoundTag();
        expected.putUUID("Owner",p.getUUID());expected.putLong("Core",zone.center().asLong());
        expected.putInt("CoreTier",zone.size().tier());expected.putInt("Horizontal",zone.size().horizontal());expected.putInt("Vertical",zone.size().vertical());
        expected.putLong("Stash",stashPos.asLong());expected.putLong("Med",medPos.asLong());expected.putLong("Salvage",salvagePos.asLong());
        expected.putUUID("MedIdentity",data.identity(medPos,MED));expected.putUUID("SalvageIdentity",data.identity(salvagePos,SALVAGE));
        expected.put("StashItems",stash.storage().serializeNBT());expected.put("Inventory",p.getInventory().save(new ListTag()));
        expected.putString("Fixture","hideout-rc4");
        require(p.containerMenu==p.inventoryMenu,"stash menu closed");
        var manifest=level.getServer().getWorldPath(LevelResource.ROOT).resolve("hideout-qa-expected.dat");
        try{require(!java.nio.file.Files.exists(manifest),"existing manifest");NbtIo.writeCompressed(expected,manifest.toFile());}
        catch(java.io.IOException e){throw new IllegalStateException("manifest write",e);}
        saved=true;
    }
    boolean tick(Minecraft mc){
        if(stage!=last){last=stage;LogUtils.getLogger().info("HIDEOUT_WORLD_SMOKE_STAGE {}",stage);}
        if(failure.get()!=null)throw new IllegalStateException("world transaction",failure.get());
        require(mc.player!=null&&mc.level!=null&&mc.getConnection()!=null,"unexpected logout");
        switch(stage){
            case 0 -> {stage=1;server(mc,this::place);}
            case 1 -> {if(placed&&++delay>=10){stage=2;server(mc,this::prepare);}}
            case 2 -> {
                if(!prepared||!(mc.screen instanceof FacilityUpgradeScreen s)||s.getMenu().reason()!=UpgradePanelRules.READY)return false;
                var b=s.children().stream().filter(Button.class::isInstance).map(Button.class::cast).findFirst().orElseThrow();
                if(!b.active)return false;
                require(s.mouseClicked(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0,0),"paid button");
                s.mouseReleased(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0,0);
                stage=3;
            }
            case 3 -> {
                if(!(mc.screen instanceof FacilityUpgradeScreen s)||s.getMenu().tier()!=2)return false;
                stage=4;server(mc,this::verifyPaid);
            }
            case 4 -> {if(paid){require(mc.screen instanceof FacilityUpgradeScreen,"paid screen");mc.screen.onClose();stage=5;}}
            case 5 -> {if(mc.screen==null){stage=6;server(mc,this::openStash);}}
            case 6 -> {
                if(!(mc.screen instanceof StashScreen s)||s.getMenu().viewEpoch()==0||!s.getMenu().slots.get(StashMenu.VISIBLE).getItem().is(Items.PAPER))return false;
                stage=7;int epoch=s.getMenu().viewEpoch();
                server(mc,p->{var m=(StashMenu)p.containerMenu;require(m.acceptsView(epoch),"stash view acknowledgment");acked=true;});
            }
            case 7 -> {
                if(!acked)return false;
                require(mc.screen instanceof StashScreen,"stash open");
                var menu=((StashScreen)mc.screen).getMenu();
                mc.gameMode.handleInventoryMouseClick(menu.containerId,StashMenu.VISIBLE,0,ClickType.QUICK_MOVE,mc.player);
                stage=8;
            }
            case 8 -> {
                if(!(mc.screen instanceof StashScreen s)||s.getMenu().slots.get(2).getItem().getCount()!=6
                        ||!s.getMenu().slots.get(StashMenu.VISIBLE).getItem().isEmpty())return false;
                s.onClose();stage=9;
            }
            case 9 -> {if(mc.screen==null){stage=10;server(mc,this::capture);}}
            case 10 -> {if(saved){LogUtils.getLogger().info(PASS);return true;}}
            default -> throw new IllegalStateException("unknown world stage");
        }
        return false;
    }
}
