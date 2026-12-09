package dev.dmzhideout.client;

import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.construction.ConstructionBlueprints;
import dev.dmzhideout.construction.FacilityLevels;
import dev.dmzhideout.med.MedClientRecipes;
import dev.dmzhideout.menu.*;
import dev.dmzhideout.zone.SafeZoneSavedData;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Graphical smoke with real menus and packets in an explicitly disposable world. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
public final class HideoutGuiSmoke {
    static final String PASS="HIDEOUT_GUI_SMOKE_PASS stash=ok med=ok trade=ok upgrade=ok close=ok conservation=ok";
    private static final String SAVE="dmzhideout-ci-gui";
    private static HideoutGuiSmoke active;
    private final AtomicReference<Throwable> failure=new AtomicReference<>();
    private volatile BlockPos stashPos,medPos,tradePos;
    private volatile boolean verified;
    private HideoutWorldSmoke world;
    private int stage,frames,lastStage=-1,epoch;
    private Screen renderedScreen;
    private HideoutGuiSmoke(){}
    static HideoutGuiSmoke begin(Minecraft mc){
        require(mc.screen instanceof TitleScreen&&mc.level==null&&mc.getConnection()==null,"expected title");
        try {
            Path expected=Path.of(System.getProperty("dmzhideout.clientSmokeDirectory")).toRealPath();
            Path actual=mc.gameDirectory.toPath().toRealPath();
            require(actual.equals(expected)&&actual.getFileName().toString().equals("run-client-smoke"),"unsafe world directory");
            require(!Files.exists(actual.resolve("saves").resolve(SAVE),java.nio.file.LinkOption.NOFOLLOW_LINKS),"existing CI world");
        }catch(java.io.IOException ex){throw new IllegalStateException("CI directory",ex);}
        var f=new HideoutGuiSmoke();active=f;
        mc.createWorldOpenFlows().createFreshLevel(SAVE,
                new LevelSettings(SAVE,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                new WorldOptions(1L,false,false),registries->registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(ResourceKey.<WorldPreset>create(Registries.WORLD_PRESET,new ResourceLocation("minecraft","flat")))
                        .value().createWorldDimensions());
        return f;
    }
    @SubscribeEvent public static void rendered(ScreenEvent.Render.Post event){
        var f=active;
        if(f==null)return;
        Screen screen=event.getScreen();
        if(screen instanceof StashScreen||screen instanceof MedScreen||screen instanceof TradeScreen||screen instanceof FacilityUpgradeScreen){
            if(f.renderedScreen!=screen){f.renderedScreen=screen;f.frames=0;}
            f.frames=Math.min(3,f.frames+1);
        }
    }
    private static void require(boolean ok,String detail){if(!ok)throw new IllegalStateException(detail);}
    private void server(Minecraft mc,Consumer<ServerPlayer> work){
        var server=mc.getSingleplayerServer();var id=mc.player.getUUID();
        require(server!=null,"missing integrated server");
        server.execute(()->{
            try{
                var player=server.getPlayerList().getPlayer(id);
                require(player!=null&&player.isAlive(),"missing server player");
                work.accept(player);
            }catch(RuntimeException|LinkageError ex){failure.compareAndSet(null,ex);}
        });
    }
    private static BlockHitResult hit(BlockPos pos){return new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);}
    private static void open(ServerPlayer p,BlockPos pos){
        var level=p.serverLevel();var state=level.getBlockState(pos);
        state.getBlock().use(state,level,pos,p,InteractionHand.MAIN_HAND,hit(pos));
    }
    private void setup(ServerPlayer p){
        var level=p.serverLevel();var origin=p.blockPosition();
        BlockPos core=origin.offset(-2,0,0);
        stashPos=origin.offset(2,0,0);medPos=origin.offset(2,0,2);tradePos=origin.offset(3,0,0);
        require(level.hasChunkAt(core)&&level.hasChunkAt(stashPos)&&level.hasChunkAt(medPos)&&level.hasChunkAt(tradePos),"fixture chunks");
        level.setBlockAndUpdate(core,HideoutBlocks.HIDEOUT_CORE.get().defaultBlockState());
        var zones=SafeZoneSavedData.of(level);
        require(zones.canClaim(level,core,SafeZoneSavedData.ownerKey(p)),"fixture claim");
        zones.claim(level,core,SafeZoneSavedData.ownerKey(p));
        level.setBlockAndUpdate(stashPos,HideoutBlocks.STASH.get().defaultBlockState());
        require(level.getBlockEntity(stashPos) instanceof StashBlockEntity,"stash entity");
        var stash=(StashBlockEntity)level.getBlockEntity(stashPos);
        stash.establishOwner(p);
        stash.storage().setStackInSlot(0,new ItemStack(Items.IRON_INGOT,12));
        stash.storage().setStackInSlot(1,new ItemStack(Items.COBBLESTONE,8));
        level.setBlockAndUpdate(medPos,HideoutBlocks.MED_STATION.get().defaultBlockState());
        var blueprint=ConstructionBlueprints.forFacility(HideoutBlocks.MED_STATION.get());
        require(blueprint!=null,"medical blueprint");
        for(var cell:blueprint.cells())level.setBlockAndUpdate(medPos.offset(cell.offset()),cell.block().defaultBlockState());
        level.setBlockAndUpdate(tradePos,HideoutBlocks.TRADING_CENTER.get().defaultBlockState());
        // Use actual registration item path; no level advancement or transaction here.
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.CONSTRUCTION_HAMMER.get()));
        p.setShiftKeyDown(true);
        try {p.getMainHandItem().getItem().useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,hit(medPos)));}
        finally {p.setShiftKeyDown(false);}
        var info=FacilityLevels.inspect(p,medPos);
        require(info!=null&&info.enrolled()&&info.tier()==1,"medical fixture enrollment");
        open(p,stashPos);
    }
    private boolean drawn(Screen s){return renderedScreen==s&&frames>=3;}
    private void resetFrames(){frames=0;}
    private static Button button(Screen s,String prefix){
        return s.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b->b.getMessage().getString().startsWith(prefix)).findFirst()
                .orElseThrow(()->new IllegalStateException("button missing: "+prefix));
    }
    private static void click(Screen s,Button b){
        require(b.visible&&b.active,"button not enabled: "+b.getMessage().getString());
        require(s.mouseClicked(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0,0),"button click not handled");
        s.mouseReleased(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0,0);
    }
    private static void disabledClick(Screen s,Button b){
        require(b.visible&&!b.active,"button should be disabled: "+b.getMessage().getString());
        s.mouseClicked(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0,0);
        s.mouseReleased(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0,0);
    }
    private static void close(Screen s){s.onClose();}
    private static void seedLockedRecipe(){
        // Client display fixture ONLY. The server has no such recipe and no craft is submitted.
        JsonObject recipe=new JsonObject();recipe.addProperty("id","dmzhideout:ci_display_only");
        recipe.addProperty("label","CI display only");recipe.addProperty("output","minecraft:paper");
        recipe.addProperty("category","OTHER");recipe.addProperty("count",1);recipe.addProperty("minimum_station_tier",3);
        JsonArray ingredients=new JsonArray();JsonObject ingredient=new JsonObject();
        ingredient.addProperty("item","minecraft:iron_ingot");ingredient.addProperty("count",1);ingredients.add(ingredient);
        recipe.add("ingredients",ingredients);JsonArray list=new JsonArray();list.add(recipe);MedClientRecipes.update(list);
    }
    boolean tick(Minecraft mc){
        if(stage!=lastStage){lastStage=stage;LogUtils.getLogger().info("HIDEOUT_GUI_SMOKE_STAGE {}",stage);}
        if(failure.get()!=null)throw new IllegalStateException("server GUI fixture",failure.get());
        if(mc.player==null||mc.level==null||mc.getConnection()==null||mc.getSingleplayerServer()==null){
            require(stage==0,"unexpected disconnect");return false;
        }
        if(mc.getOverlay()!=null)return false;
        switch(stage){
            case 0 -> {
                if(mc.screen!=null)return false;
                var window=mc.getWindow();
                int width=window.getGuiScaledWidth(),height=window.getGuiScaledHeight();
                LogUtils.getLogger().info("HIDEOUT_GUI_SMOKE_DISPLAY framebuffer={}x{} gui={}x{} scale={}",
                        window.getWidth(),window.getHeight(),width,height,window.getGuiScale());
                require(width>=574&&height>=297,"GUI fixture requires sufficient resolution: "+width+"x"+height);
                require(mc.options.guiScale().get()==2,"expected GUI scale 2");
                stage=1;server(mc,this::setup);
            }
            case 1 -> {
                if(!(mc.screen instanceof StashScreen screen)||!drawn(screen))return false;
                StashMenu menu=screen.getMenu();
                if(menu.viewEpoch()==0||menu.occupied()!=2||menu.slots.get(0).getItem().getCount()!=12)return false;
                require(menu.owner()&&menu.tier()==1&&menu.capacity()==270,"stash synchronized state");
                epoch=menu.viewEpoch();
                click(screen,button(screen,"ALL"));resetFrames();stage=2;
            }
            case 2 -> {
                if(!(mc.screen instanceof StashScreen screen)||!drawn(screen))return false;
                var menu=screen.getMenu();
                if(menu.filterIndex()!=1||menu.viewEpoch()==epoch)return false;
                require(menu.occupied()==2,"filter conservation");
                close(screen);stage=3;
            }
            case 3 -> {
                if(mc.screen!=null)return false;
                stage=4;server(mc,p->open(p,medPos));
            }
            case 4 -> {
                if(!(mc.screen instanceof MedScreen screen)||!drawn(screen)||screen.getMenu().stationTier()!=1)return false;
                seedLockedRecipe();resetFrames();stage=5;
            }
            case 5 -> {
                if(!(mc.screen instanceof MedScreen screen)||!drawn(screen))return false;
                var locked=screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .filter(b->b.visible&&b.getMessage().getString().contains("3")).findFirst().orElseThrow();
                disabledClick(screen,locked);
                click(screen,button(screen,"HEAL /"));resetFrames();stage=6;
            }
            case 6 -> {
                if(!(mc.screen instanceof MedScreen screen)||!drawn(screen))return false;
                disabledClick(screen,button(screen,"APPLY /"));
                click(screen,button(screen,"CRAFT /"));resetFrames();stage=7;
            }
            case 7 -> {
                if(!(mc.screen instanceof MedScreen screen)||!drawn(screen))return false;
                require(!button(screen,"APPLY /").visible,"craft tab restored");
                MedClientRecipes.clear();close(screen);stage=8;
            }
            case 8 -> {
                if(mc.screen!=null)return false;
                stage=9;server(mc,p->open(p,tradePos));
            }
            case 9 -> {
                if(!(mc.screen instanceof TradeScreen screen)||!drawn(screen)||screen.getMenu().stationTier()!=1)return false;
                require(screen.getMenu().hasStash()&&screen.getMenu().basketLimit()==6,"trade synced stash and tier");
                disabledClick(screen,button(screen,"SELL / 一括売却"));
                click(screen,button(screen,"BUY / 購入"));resetFrames();stage=10;
            }
            case 10 -> {
                if(!(mc.screen instanceof TradeScreen screen)||!drawn(screen))return false;
                disabledClick(screen,button(screen,"BUY / 購入確定"));
                click(screen,button(screen,"支払："));resetFrames();stage=11;
            }
            case 11 -> {
                if(!(mc.screen instanceof TradeScreen screen)||!drawn(screen))return false;
                require(button(screen,"支払：STASH").visible,"pay source toggle");
                click(screen,button(screen,"SELL / 売却"));resetFrames();stage=12;
            }
            case 12 -> {
                if(!(mc.screen instanceof TradeScreen screen)||!drawn(screen))return false;
                require(!button(screen,"支払：").visible,"sell tab restored");
                close(screen);stage=13;
            }
            case 13 -> {
                if(mc.screen!=null)return false;
                stage=14;server(mc,p->require(FacilityUpgradeMenu.open(p,medPos),"upgrade menu open"));
            }
            case 14 -> {
                if(!(mc.screen instanceof FacilityUpgradeScreen screen)||!drawn(screen)||screen.getMenu().tier()!=1)return false;
                var menu=screen.getMenu();
                if(menu.materialCount()==0)return false;
                require(menu.core()==1&&menu.requiredCore()==2&&menu.reason()==dev.dmzhideout.construction.UpgradePanelRules.CORE,"upgrade locked by core");
                var buttons=screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
                require(buttons.size()==2,"upgrade controls");
                disabledClick(screen,buttons.get(0));click(screen,buttons.get(1));stage=15;
            }
            case 15 -> {
                if(mc.screen!=null)return false;
                stage=16;server(mc,p->{
                    var stash=(StashBlockEntity)p.serverLevel().getBlockEntity(stashPos);
                    require(stash.storage().getStackInSlot(0).is(Items.IRON_INGOT)&&stash.storage().getStackInSlot(0).getCount()==12
                            &&stash.storage().getStackInSlot(1).is(Items.COBBLESTONE)&&stash.storage().getStackInSlot(1).getCount()==8,"stash unchanged");
                    int occupied=0;for(int i=0;i<stash.capacity();i++)if(!stash.storage().getStackInSlot(i).isEmpty())occupied++;
                    require(occupied==2&&FacilityLevels.inspect(p,medPos).tier()==1&&p.containerMenu==p.inventoryMenu,"no unauthorized mutation and menus closed");
                    verified=true;
                });
            }
            case 16 -> {
                if(!verified)return false;
                LogUtils.getLogger().info(PASS);
                active=null;world=new HideoutWorldSmoke(stashPos,medPos);
                stage=17;
            }
            case 17 -> {if(world.tick(mc))return true;}
            default -> throw new IllegalStateException("unknown GUI stage");
        }
        return false;
    }
}
