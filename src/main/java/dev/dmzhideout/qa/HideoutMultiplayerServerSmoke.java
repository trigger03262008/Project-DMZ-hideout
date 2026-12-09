package dev.dmzhideout.qa;

import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.menu.StashMenu;
import dev.dmzhideout.zone.SafeZoneSavedData;
import java.nio.file.*;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Explicitly opt-in loopback dedicated QA. Real logged-in players, not FakePlayers. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HideoutMultiplayerServerSmoke {
    private static final String OWNER="HideoutQAOwner",GUEST="HideoutQAGuest",TEAM="hideoutqa";
    private static final String PASS="HIDEOUT_MULTIPLAYER_SMOKE_PASS private=ok shared=ok stale=ok race=ok reconnect=ok revoked=ok";
    private static int stage,age;
    private static BlockPos core,stashPos;
    private static UUID guestId;
    private static int guestPaper;
    private static Path control;
    private static boolean finished;
    private HideoutMultiplayerServerSmoke(){}
    private static void require(boolean ok,String detail){if(!ok)throw new IllegalStateException(detail);}
    private static void signal(String phase)throws java.io.IOException{
        Path tmp=control.resolve("phase.tmp");
        Files.writeString(tmp,phase);
        Files.move(tmp,control.resolve("phase"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
    }
    private static void next(int next){stage=next;age=0;LogUtils.getLogger().info("HIDEOUT_MULTIPLAYER_STAGE {}",next);}
    private static int paper(ServerPlayer p){return p.getInventory().items.stream().filter(s->s.is(Items.PAPER)).mapToInt(ItemStack::getCount).sum();}
    private static StashBlockEntity stash(MinecraftServer server){
        var be=server.overworld().getBlockEntity(stashPos);
        require(be instanceof StashBlockEntity,"stash missing");return (StashBlockEntity)be;
    }
    private static void open(ServerPlayer p){
        var level=p.serverLevel();var state=level.getBlockState(stashPos);
        state.getBlock().use(state,level,stashPos,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(stashPos),Direction.UP,stashPos,false));
    }
    private static boolean ready(ServerPlayer p){
        return p.containerMenu instanceof StashMenu m&&m.acceptsView(m.viewEpoch());
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||finished||!Boolean.getBoolean("dmzhideout.multiplayerSmoke"))return;
        var server=event.getServer();
        try{
            if(control==null){
                require(server.isDedicatedServer(),"not dedicated");
                var root=server.getWorldPath(LevelResource.ROOT).toRealPath().getParent();
                require(root.getFileName().toString().equals("smoke-multiplayer"),"not CI server directory");
                control=root.resolve("control").toRealPath();
                require(Files.isRegularFile(control.resolve("fixture"))&&"hideout-multiplayer-rc6".equals(Files.readString(control.resolve("fixture"))),"missing fixture");
                var properties=new java.util.Properties();
                try(var in=Files.newInputStream(root.resolve("server.properties"))){properties.load(in);}
                require("127.0.0.1".equals(properties.getProperty("server-ip"))&&"false".equals(properties.getProperty("online-mode")),"offline QA must be loopback");
                signal("join");
            }
            age++;
            require(age<18000,"stage timeout "+stage);
            var list=server.getPlayerList();
            var a=list.getPlayerByName(OWNER);var b=list.getPlayerByName(GUEST);
            require(list.getPlayers().stream().allMatch(p->p.getScoreboardName().equals(OWNER)||p.getScoreboardName().equals(GUEST)),"unexpected account");
            if(stage==0){
                if(a==null||b==null)return;
                require(!a.getUUID().equals(b.getUUID())&&a.serverLevel()==server.overworld()&&b.serverLevel()==server.overworld(),"distinct players");
                var level=server.overworld();var origin=a.blockPosition();
                core=origin.offset(2,0,0);stashPos=origin.offset(3,0,0);
                b.teleportTo(a.getX(),a.getY(),a.getZ()+1);
                level.setBlockAndUpdate(core,HideoutBlocks.HIDEOUT_CORE.get().defaultBlockState());
                var zones=SafeZoneSavedData.of(level);
                zones.claim(level,core,SafeZoneSavedData.ownerKey(a));
                level.setBlockAndUpdate(stashPos,HideoutBlocks.STASH.get().defaultBlockState());
                var s=stash(server);s.establishOwner(a);
                var paper=new ItemStack(Items.PAPER,12);s.storage().setStackInSlot(0,paper);
                var locked=new ItemStack(Items.COBBLESTONE,5);locked.getOrCreateTag().putString("qa","locked");
                s.storage().setStackInSlot(1,locked);require(s.toggleLock(a,1),"lock");
                require(zones.isOwner(a,zones.coreAt(level,core))&&!zones.isOwner(b,zones.coreAt(level,core)),"private core");
                require(!s.canAccess(b)&&!s.toggleShared(b)&&!s.toggleLock(b,1),"private stash");
                open(b);require(b.containerMenu==b.inventoryMenu,"foreign menu denied");
                var board=server.getScoreboard();var team=board.addPlayerTeam(TEAM);
                board.addPlayerToTeam(OWNER,team);board.addPlayerToTeam(GUEST,team);
                require(zones.sharePersonalCore(a,zones.personalCore(a))&&zones.isOwner(b,zones.coreAt(level,core)),"team claim");
                require(s.toggleShared(a)&&s.canAccess(b)&&!s.isOwner(b),"team stash");
                open(a);open(b);next(1);
            } else if(stage==1){
                require(a!=null&&b!=null,"early disconnect");
                if(!ready(a)||!ready(b))return;
                var ma=(StashMenu)a.containerMenu;var mb=(StashMenu)b.containerMenu;int old=mb.viewEpoch();
                // Two server menu clicks in the same tick with the same old view.
                ma.clicked(0,0,ClickType.QUICK_MOVE,a);
                mb.clicked(0,0,ClickType.QUICK_MOVE,b);
                var s=stash(server);
                require(paper(a)==12&&paper(b)==0&&s.storage().getStackInSlot(0).isEmpty(),"stale concurrent withdrawal");
                require(!mb.acceptsView(old),"old view rejected");
                require(s.isLocked(1)&&s.storage().getStackInSlot(1).getCount()==5,"locked retained");
                s.storage().setStackInSlot(0,new ItemStack(Items.PAPER,7));next(2);
            } else if(stage==2){
                require(a!=null&&b!=null,"early disconnect");
                if(!ready(a)||!ready(b))return;
                signal("race");next(3);
            } else if(stage==3){
                require(a!=null&&b!=null,"race disconnect");
                if(!Files.isRegularFile(control.resolve("owner-clicked"))||!Files.isRegularFile(control.resolve("guest-clicked")))return;
                var s=stash(server);
                if(!s.storage().getStackInSlot(0).isEmpty())return;
                require(paper(a)+paper(b)==19,"two network clicks conservation");
                require(s.isLocked(1)&&s.storage().getStackInSlot(1).getCount()==5,"locked after race");
                guestPaper=paper(b);guestId=b.getUUID();signal("disconnect");next(4);
            } else if(stage==4){
                require(a!=null,"owner disconnected");
                if(b!=null)return;
                signal("rejoin");next(5);
            } else if(stage==5){
                require(a!=null,"owner disconnected");
                if(b==null)return;
                var s=stash(server);var zones=SafeZoneSavedData.of(server.overworld());
                require(b.getUUID().equals(guestId)&&paper(b)==guestPaper&&paper(a)+paper(b)==19,"reconnect identity and inventory");
                require(zones.isOwner(b,zones.coreAt(server.overworld(),core))&&s.canAccess(b)&&s.isShared()&&s.isLocked(1)
                        &&s.storage().getStackInSlot(1).getTag()!=null&&"locked".equals(s.storage().getStackInSlot(1).getTag().getString("qa")),"reconnect access and NBT");
                b.teleportTo(a.getX(),a.getY(),a.getZ()+1);open(b);next(6);
            } else if(stage==6){
                require(a!=null&&b!=null,"reconnect lost");
                if(!ready(b))return;
                var menu=(StashMenu)b.containerMenu;
                var team=server.getScoreboard().getPlayerTeam(TEAM);
                server.getScoreboard().removePlayerFromTeam(GUEST,team);
                require(!stash(server).canAccess(b)&&!menu.stillValid(b),"membership revocation");
                menu.clicked(1,0,ClickType.QUICK_MOVE,b);
                require(stash(server).storage().getStackInSlot(1).getCount()==5&&paper(a)+paper(b)==19,"revoked click no mutation");
                next(7);
            } else if(stage==7){
                require(a!=null&&b!=null,"final disconnect");
                if(b.containerMenu!=b.inventoryMenu)return;
                open(b);require(b.containerMenu==b.inventoryMenu,"revoked reopening denied");
                require(!SafeZoneSavedData.of(server.overworld()).isOwner(b,SafeZoneSavedData.of(server.overworld()).coreAt(server.overworld(),core)),"team claim revoked");
                signal("done");LogUtils.getLogger().info(PASS);finished=true;
            }
        }catch(Exception|LinkageError failure){
            finished=true;LogUtils.getLogger().error("HIDEOUT_MULTIPLAYER_SMOKE_FAIL stage="+stage,failure);
            try{if(control!=null)signal("fail");}catch(java.io.IOException ignored){}
        }
    }
}
