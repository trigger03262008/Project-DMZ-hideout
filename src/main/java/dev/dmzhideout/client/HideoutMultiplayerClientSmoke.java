package dev.dmzhideout.client;

import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.inventory.ClickType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Two independent development clients, only connect to a loopback QA server. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
public final class HideoutMultiplayerClientSmoke {
    private static final String ROLE=System.getProperty("dmzhideout.multiplayerRole","");
    private static boolean connected,clicked,disconnected,rejoined,finished;
    private static int raceTicks;
    private static long start;
    private static Path control;
    private HideoutMultiplayerClientSmoke(){}
    private static void require(boolean ok,String detail){if(!ok)throw new IllegalStateException(detail);}
    private static void connect(Minecraft mc){
        String address="127.0.0.1:25577";
        ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString(address),new ServerData("Hideout QA",address,false),false);
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||ROLE.isEmpty()||FMLEnvironment.production||finished)return;
        var mc=Minecraft.getInstance();
        try{
            if(start==0)start=System.nanoTime();
            require(System.nanoTime()-start<900_000_000_000L,"client timeout");
            if(control==null){
                require(ROLE.equals("owner")||ROLE.equals("guest"),"role");
                Path actual=mc.gameDirectory.toPath().toRealPath();
                require(actual.getFileName().toString().equals("run-multiplayer-smoke")&&actual.equals(Path.of(System.getProperty("dmzhideout.multiplayerDirectory")).toRealPath()),"isolated directory");
                control=Path.of(System.getProperty("dmzhideout.multiplayerControl")).toRealPath();
                require("hideout-multiplayer-rc6".equals(Files.readString(control.resolve("fixture"))),"fixture");
            }
            Path phaseFile=control.resolve("phase");if(!Files.exists(phaseFile))return;
            String phase=Files.readString(phaseFile);
            require(!phase.equals("fail"),"server failure");
            if(!connected&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null&&phase.equals("join")){
                require(mc.getUser().getName().equals(ROLE.equals("owner")?"HideoutQAOwner":"HideoutQAGuest"),"username");
                connected=true;connect(mc);return;
            }
            if(phase.equals("race")&&!clicked&&mc.screen instanceof StashScreen screen&&mc.player!=null&&mc.gameMode!=null){
                if(++raceTicks<5)return;
                mc.gameMode.handleInventoryMouseClick(screen.getMenu().containerId,0,0,ClickType.QUICK_MOVE,mc.player);
                Files.writeString(control.resolve(ROLE+"-clicked"),"sent");clicked=true;
            }
            if(ROLE.equals("guest")&&phase.equals("disconnect")&&!disconnected&&mc.level!=null){
                disconnected=true;mc.level.disconnect();mc.clearLevel(new TitleScreen());return;
            }
            if(ROLE.equals("guest")&&phase.equals("rejoin")&&disconnected&&!rejoined&&mc.level==null&&mc.screen instanceof TitleScreen){
                rejoined=true;connect(mc);return;
            }
            if(phase.equals("done")){
                require(clicked&&mc.player!=null&&(!ROLE.equals("guest")||rejoined),"client evidence");
                LogUtils.getLogger().info("HIDEOUT_MULTIPLAYER_CLIENT_PASS {}",ROLE);finished=true;mc.stop();
            }
        }catch(Exception|LinkageError e){
            LogUtils.getLogger().error("HIDEOUT_MULTIPLAYER_CLIENT_FAIL "+ROLE,e);finished=true;mc.stop();
        }
    }
}
