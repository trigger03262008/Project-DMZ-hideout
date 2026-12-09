package dev.dmzhideout.client;

import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Opt-in isolated development client. No world, player or account is used. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
public final class HideoutClientSmoke {
    private static final boolean REQUESTED=Boolean.getBoolean("dmzhideout.clientSmoke")
            || "1".equals(System.getenv("DMZHIDEOUT_CLIENT_SMOKE"));
    private static final boolean ENABLED=REQUESTED && !FMLEnvironment.production;
    private static long firstTick;
    private static int titleFrames;
    private static boolean finished,announced;
    private static String lastState="";
    private static HideoutGuiSmoke gui;
    private static HideoutIntegrationSmoke integration;
    private HideoutClientSmoke(){}
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent event){
        if(!ENABLED||finished||event.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.screen instanceof TitleScreen && mc.getOverlay()==null && mc.player==null && mc.level==null)
            titleFrames=Math.min(3,titleFrames+1);
        else titleFrames=0;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!REQUESTED||finished||event.phase!=TickEvent.Phase.END)return;
        if(!announced){
            announced=true;
            LogUtils.getLogger().info("HIDEOUT_CLIENT_SMOKE_BOOT requested={} production={} enabled={}",REQUESTED,FMLEnvironment.production,ENABLED);
        }
        if(!ENABLED)return;
        Minecraft mc=Minecraft.getInstance();
        long now=System.nanoTime();
        if(firstTick==0)firstTick=now;
        String state=(mc.screen==null?"none":mc.screen.getClass().getName())+" overlay="+
                (mc.getOverlay()==null?"none":mc.getOverlay().getClass().getName());
        if(!state.equals(lastState)){
            lastState=state;
            LogUtils.getLogger().info("HIDEOUT_CLIENT_SMOKE_STATE {}",state);
        }
        try {
            String directory=System.getProperty("dmzhideout.clientSmokeDirectory","");
            require(!directory.isBlank() && mc.gameDirectory.toPath().toAbsolutePath().normalize().equals(Path.of(directory).toAbsolutePath().normalize()),"not isolated smoke directory");
            if(integration!=null){
                require(now-firstTick<360_000_000_000L,"integration checkpoint timeout");
                if(!integration.tick(mc))return;
                LogUtils.getLogger().info(HideoutIntegrationSmoke.PASS);
                finished=true;mc.stop();return;
            }
            if(gui!=null){
                require(now-firstTick<360_000_000_000L,"GUI checkpoint timeout");
                if(!gui.tick(mc))return;
                LogUtils.getLogger().info(HideoutGuiSmoke.PASS);
                finished=true;mc.stop();return;
            }
            require(mc.player==null && mc.level==null && mc.getConnection()==null,"unexpected world or connection");
            require(now-firstTick<360_000_000_000L,"title checkpoint timeout: "+state);
            if(titleFrames<3||!(mc.screen instanceof TitleScreen)||mc.getOverlay()!=null)return;
            require(ModList.get().isLoaded(DMZHideout.MOD_ID),"Hideout not loaded");
            require(HideoutClientScreens.registeredForSmoke(),"menu screen registration incomplete");
            require(HideoutBlocks.STASH_MENU.isPresent()&&HideoutBlocks.MED_MENU.isPresent()
                    &&HideoutBlocks.TRADE_MENU.isPresent()&&HideoutBlocks.UPGRADE_MENU.isPresent(),"menu types missing");
            require(HideoutBlocks.HIDEOUT_CORE.isPresent()&&HideoutBlocks.STASH.isPresent()
                    &&HideoutBlocks.MED_STATION.isPresent()&&HideoutBlocks.TRADING_CENTER.isPresent()
                    &&HideoutBlocks.SALVAGE_WORKBENCH.isPresent()&&HideoutBlocks.CONSTRUCTION_HAMMER.isPresent(),"facility registry missing");
            for(String id:java.util.List.of("hideout_core","stash","med_station","trading_center","salvage_workbench"))
                require(mc.getResourceManager().getResource(new ResourceLocation(DMZHideout.MOD_ID,"blockstates/"+id+".json")).isPresent(),"missing blockstate "+id);
            require(mc.getResourceManager().getResource(new ResourceLocation(DMZHideout.MOD_ID,"models/item/construction_hammer.json")).isPresent(),"missing hammer model");
            LogUtils.getLogger().info("HIDEOUT_CLIENT_SMOKE_PASS title_frames=3 menus=4 facilities=5 resources=ok");
            if(Boolean.getBoolean("dmzhideout.integrationSmoke")) integration=HideoutIntegrationSmoke.begin(mc);
            else gui=HideoutGuiSmoke.begin(mc);
            firstTick=System.nanoTime();
            return;
        }catch(RuntimeException|LinkageError error){
            LogUtils.getLogger().error("HIDEOUT_CLIENT_SMOKE_FAIL",error);
        }
        finished=true;
        mc.stop();
    }
    private static void require(boolean condition,String detail){if(!condition)throw new IllegalStateException(detail);}
}
