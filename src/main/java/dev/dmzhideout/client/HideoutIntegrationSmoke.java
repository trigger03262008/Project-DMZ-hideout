package dev.dmzhideout.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.compat.*;
import dev.dmzhideout.med.MedRecipes;
import dev.dmzhideout.menu.TradeMenu;
import dev.dmzhideout.zone.SafeZoneSavedData;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Real player, actual MOD APIs and saved data in a development-only disposable world. */
final class HideoutIntegrationSmoke {
    static final String PASS="HIDEOUT_INTEGRATION_SMOKE_PASS mods=5 craft=ok health_cash=ok buy=ok sell=ok loot=ok inventory=ok";
    private static final String SAVE="dmzhideout-ci-integration",TRADER="dmztraders:field_medic";
    private final AtomicReference<Throwable> failure=new AtomicReference<>();
    private volatile boolean done;
    private int stage;
    static HideoutIntegrationSmoke begin(Minecraft mc){
        require(mc.screen instanceof TitleScreen&&mc.level==null,"title");
        try{
            Path actual=mc.gameDirectory.toPath().toRealPath(),expected=Path.of(System.getProperty("dmzhideout.clientSmokeDirectory")).toRealPath();
            require(actual.equals(expected)&&actual.getFileName().toString().equals("run-client-smoke")&&!Files.exists(actual.resolve("saves").resolve(SAVE)),"unsafe fixture directory");
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
        for(String id:java.util.List.of("dmzpda","dmzhealth","dmzinventory","dmztraders","dmzloot"))require(dev.dmzhideout.compat.HealthModIdentity.isLoaded(id),"missing "+id);
        var f=new HideoutIntegrationSmoke();
        mc.createWorldOpenFlows().createFreshLevel(SAVE,new LevelSettings(SAVE,GameType.SURVIVAL,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                new WorldOptions(2L,false,false),registries->registries.registryOrThrow(Registries.WORLD_PRESET)
                .getHolderOrThrow(ResourceKey.<WorldPreset>create(Registries.WORLD_PRESET,new ResourceLocation("minecraft","flat"))).value().createWorldDimensions());
        return f;
    }
    private static void require(boolean ok,String detail){if(!ok)throw new IllegalStateException(detail);}
    private static Object call(String clazz,String method,Class<?>[] types,Object...args)throws ReflectiveOperationException{
        return Class.forName(clazz).getMethod(method,types).invoke(null,args);
    }
    private static long balance(ServerPlayer p)throws ReflectiveOperationException{
        return ((Number)call("dev.dmzpda.cash.CashApi","balance",new Class<?>[]{ServerPlayer.class},p)).longValue();
    }
    private static Item item(String id){
        var i=ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));require(i!=null&&i!=Items.AIR,"missing item "+id);return i;
    }
    private static int count(ServerPlayer p,Item item){return p.getInventory().items.stream().filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();}
    private static int count(StashBlockEntity s,Item item){return s.countMatching(v->v.is(item));}
    private static void open(ServerPlayer p,BlockPos at){
        var level=p.serverLevel();var state=level.getBlockState(at);
        state.getBlock().use(state,level,at,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false));
    }
    private static void infrastructure(ServerPlayer p,BlockPos med,BlockPos salvage,StashBlockEntity stash)throws ReflectiveOperationException{
        var level=p.serverLevel();
        var station=(dev.dmzhideout.block.FacilityBlockEntity)level.getBlockEntity(med);
        var bench=(dev.dmzhideout.block.PoweredFacilityBlockEntity)level.getBlockEntity(salvage);
        var cfg=java.util.List.of(dev.dmzhideout.config.HideoutConfig.REQUIRE_FACILITY_POWER,
                dev.dmzhideout.config.HideoutConfig.REQUIRE_FACILITY_WATER,
                dev.dmzhideout.config.HideoutConfig.REQUIRE_FACILITY_SUPPLIES,
                dev.dmzhideout.config.HideoutConfig.REQUIRE_FACILITY_MAINTENANCE);
        var previous=cfg.stream().map(v->v.get()).toList();
        try {
            cfg.forEach(v->v.set(true));
            // Seed FE via persisted NBT to avoid a wall-clock charging delay. Production
            // generator and capability charging run in the packaged-server smoke.
            var seed=station.saveWithoutMetadata();seed.putInt("FacilityEnergy",4000);station.load(seed);
            seed=bench.saveWithoutMetadata();seed.putInt("FacilityEnergy",2000);bench.load(seed);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.MEDICAL_SUPPLY_PACK.get()));
            open(p,med);require(station.supplies()==20&&p.getMainHandItem().isEmpty(),"medical supply item");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.MAINTENANCE_KIT.get()));
            open(p,med);require(station.condition()==250&&p.getMainHandItem().isEmpty(),"medical maintenance item");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.WORKSHOP_SUPPLY_PACK.get()));
            open(p,salvage);require(bench.supplies()==20&&p.getMainHandItem().isEmpty(),"workshop supply item");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HideoutBlocks.MAINTENANCE_KIT.get()));
            open(p,salvage);require(bench.condition()==250&&p.getMainHandItem().isEmpty(),"workshop maintenance item");
            // Missing water must preserve every earlier reservation and materials.
            stash.storage().setStackInSlot(0,new ItemStack(Items.STRING,2));
            stash.storage().setStackInSlot(1,new ItemStack(Items.PAPER,1));
            var old=stash.storage().serializeNBT();
            require(!MedRecipes.craft(p,med,"dmzhideout:bandage",true,true)
                    &&stash.storage().serializeNBT().equals(old)&&station.energy()==4000
                    &&station.supplies()==20&&station.condition()==250,"dry craft atomic refusal");
            var port=station.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER,Direction.NORTH)
                    .orElseThrow(()->new IllegalStateException("medical water port"));
            require(port.fill(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),
                    net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)==1000,"water load");
            require(MedRecipes.craft(p,med,"dmzhideout:bandage",true,true)&&station.energy()==3760
                    &&station.medicalWater()==900&&station.supplies()==19&&station.condition()==248,"medical resource debit");
            require(!MedRecipes.craft(p,med,"dmzhideout:bandage",true,true)&&station.energy()==3760
                    &&station.medicalWater()==900&&station.supplies()==19&&station.condition()==248,"duplicate craft no debit");
            call("dev.dmzcore.api.HealthIntegrationApi","applyMetabolicDamage",new Class<?>[]{ServerPlayer.class,double.class},p,5.0);
            int quote=MedicalCompat.quote(p);long cash=balance(p);
            require(quote>0&&cash>=quote&&!MedicalCompat.heal(p),"positionless treatment cannot bypass gates");
            require(MedicalCompat.healAt(p,med)&&balance(p)==cash-quote&&station.energy()==2960
                    &&station.medicalWater()==400&&station.supplies()==16&&station.condition()==243,"treatment resource debit");
            require(!MedicalCompat.healAt(p,med)&&balance(p)==cash-quote&&station.energy()==2960
                    &&station.medicalWater()==400&&station.supplies()==16&&station.condition()==243,"repeat treatment no debit");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item("dmzloot:broken_alarm_clock")));
            require(SalvageCompat.use(p,salvage)&&count(p,item("dmzloot:broken_alarm_clock"))==0&&bench.energy()==1880
                    &&bench.supplies()==19&&bench.condition()==247,"salvage resource debit");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            require(SalvageCompat.use(p,salvage)&&bench.energy()==1880&&bench.supplies()==19&&bench.condition()==247,"help no debit");
            LogUtils.getLogger().info("HIDEOUT_INTEGRATION_INFRASTRUCTURE_PASS");
        }finally{
            for(int i=0;i<cfg.size();i++)cfg.get(i).set(previous.get(i));
        }
    }
    private void run(ServerPlayer p)throws ReflectiveOperationException{
        var level=p.serverLevel();var origin=p.blockPosition();
        BlockPos core=origin.offset(-2,0,0),stashPos=origin.offset(2,0,0),med=origin.offset(2,0,1),trade=origin.offset(3,0,0),salvage=origin.offset(0,0,3);
        level.setBlockAndUpdate(core,HideoutBlocks.HIDEOUT_CORE.get().defaultBlockState());
        var zones=SafeZoneSavedData.of(level);zones.claim(level,core,SafeZoneSavedData.ownerKey(p));
        level.setBlockAndUpdate(stashPos,HideoutBlocks.STASH.get().defaultBlockState());
        var stash=(StashBlockEntity)level.getBlockEntity(stashPos);stash.establishOwner(p);
        level.setBlockAndUpdate(med,HideoutBlocks.MED_STATION.get().defaultBlockState());
        level.setBlockAndUpdate(trade,HideoutBlocks.TRADING_CENTER.get().defaultBlockState());
        level.setBlockAndUpdate(salvage,HideoutBlocks.SALVAGE_WORKBENCH.get().defaultBlockState());
        require(MedRecipes.snapshot().size()>=10,"all ten Health recipes loaded");
        Item bandage=item("dmzcore:bandage");
        stash.storage().setStackInSlot(0,new ItemStack(Items.STRING,2));
        stash.storage().setStackInSlot(1,new ItemStack(Items.PAPER,1));
        require(MedRecipes.craft(p,med,"dmzhideout:bandage",true,true),"craft bandage");
        require(count(stash,bandage)==1&&count(stash,Items.STRING)==0&&count(stash,Items.PAPER)==0,"craft exact stock");
        require(!MedRecipes.craft(p,med,"dmzhideout:bandage",true,true)&&count(stash,bandage)==1,"no duplicate craft");
        require(!MedRecipes.craft(p,med,"dmzhideout:ifak",true,true),"locked tier");
        // Neither output destination has room, even after material deductions.
        // Restore the normal integration fixture only after verifying rollback.
        var playerItems=p.getInventory().save(new net.minecraft.nbt.ListTag());
        var stashItems=stash.storage().serializeNBT();
        for(int i=0;i<stash.capacity();i++)stash.storage().setStackInSlot(i,new ItemStack(Items.COBBLESTONE,64));
        stash.storage().setStackInSlot(0,new ItemStack(Items.STRING,3));
        stash.storage().setStackInSlot(1,new ItemStack(Items.PAPER,2));
        for(int i=0;i<p.getInventory().items.size();i++)p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        var fullPlayer=p.getInventory().save(new net.minecraft.nbt.ListTag());
        var fullStash=stash.storage().serializeNBT();
        require(!MedRecipes.craft(p,med,"dmzhideout:bandage",true,false),"full destinations rejected");
        require(fullPlayer.equals(p.getInventory().save(new net.minecraft.nbt.ListTag()))
                && fullStash.equals(stash.storage().serializeNBT()),"full destinations exact rollback");
        p.getInventory().load(playerItems);p.getInventory().setChanged();
        stash.storage().deserializeNBT(stashItems);stash.setChanged();
        LogUtils.getLogger().info("HIDEOUT_INTEGRATION_MED_ROLLBACK_PASS");
        call("dev.dmzcore.api.HealthIntegrationApi","applyMetabolicDamage",new Class<?>[]{ServerPlayer.class,double.class},p,5.0);
        int quote=MedicalCompat.quote(p);require(quote>0,"injury quote");
        long cash=balance(p);
        require(cash>=quote&&MedicalCompat.heal(p)&&MedicalCompat.quote(p)==0&&balance(p)==cash-quote,"health exact CASH payment");
        require(!MedicalCompat.heal(p)&&balance(p)==cash-quote,"duplicate healing no debit");
        open(p,trade);require(p.containerMenu instanceof TradeMenu,"real trade menu");
        require(TradingCompat.traderExists(TRADER),"medic catalog");
        long before=balance(p);
        require(TradingCompat.trade(p,trade,TRADER,"dmztraders:sell_bandage",true,false,true),"buy to stash");
        require(balance(p)==before-60&&count(stash,bandage)==2,"purchase exact settlement");
        String offer=TradingCompat.buybackOffer(TRADER,new ItemStack(bandage));
        require(offer.equals("dmztraders:buy_bandage"),"buyback match");
        JsonObject line=new JsonObject();line.addProperty("offer",offer);line.addProperty("item","dmzcore:bandage");line.addProperty("count",2);
        JsonArray basket=new JsonArray();basket.add(line);
        long sellQuote=TradingCompat.quoteBasket(p,trade,TRADER,basket);
        require(sellQuote==60&&TradingCompat.sellBasket(p,trade,TRADER,basket)==sellQuote,"basket sell");
        require(count(stash,bandage)==0&&balance(p)==before,"sale exact settlement");
        require(TradingCompat.sellBasket(p,trade,TRADER,basket)<0&&balance(p)==before,"duplicate sale denied");
        p.closeContainer();
        Item junk=item("dmzloot:broken_alarm_clock"),spring=item("dmzloot:spring"),screw=item("dmzloot:screw"),glass=item("dmzloot:scrap_glass");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(junk));
        require(SalvageCompat.use(p,salvage),"Loot salvage");
        require(count(p,junk)==0&&count(p,spring)==1&&count(p,screw)==3&&count(p,glass)==1,"salvage conservation");
        Object width=call("dev.dmzinventory.api.InventoryApi","gridWidth",new Class<?>[]{ItemStack.class},new ItemStack(screw));
        Object lootWidth=call("dev.dmzloot.api.LootApi","gridWidth",new Class<?>[]{ItemStack.class},new ItemStack(screw));
        require(width.equals(lootWidth)&&((Number)width).intValue()>0,"Inventory Loot grid metadata");
        require(count(stash,bandage)==0&&count(p,bandage)==0,"no duplicate medical stock");
        infrastructure(p,med,salvage,stash);
        open(p,stashPos);done=true;
    }
    boolean tick(Minecraft mc){
        if(failure.get()!=null)throw new IllegalStateException("integration transactions",failure.get());
        if(stage==0){
            if(mc.player==null||mc.level==null||mc.getSingleplayerServer()==null||mc.screen!=null)return false;
            stage=1;
            var id=mc.player.getUUID();var server=mc.getSingleplayerServer();
            server.execute(()->{try{var p=server.getPlayerList().getPlayer(id);require(p!=null,"real player");run(p);}catch(Exception|LinkageError e){failure.compareAndSet(null,e);}});
        }
        if(stage==1&&done&&mc.screen instanceof StashScreen screen&&screen.getMenu().viewEpoch()!=0){
            require(HideoutRigBridge.installed(),"Inventory rig bridge loaded");
            try{Class.forName("dev.dmzinventory.client.ClientRigState").getMethod("equipped");Class.forName("dev.dmzinventory.client.RigClientActions").getMethod("equipCell",int.class);}
            catch(ReflectiveOperationException e){throw new IllegalStateException("rig API",e);}
            screen.onClose();stage=2;
        }
        return stage==2&&mc.screen==null;
    }
}
