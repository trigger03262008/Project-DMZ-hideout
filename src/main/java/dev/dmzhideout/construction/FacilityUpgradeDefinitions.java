package dev.dmzhideout.construction;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Six upgrade definitions, atomically replaced on reload. First matching profile wins. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class FacilityUpgradeDefinitions {
    public static final int MAX_MATERIALS=4;
    public record Material(Item item,int count) {}
    public record Definition(int minimumCoreTier,List<Material> materials) {}
    private record Key(ResourceLocation facility,int target) {}
    private record Snapshot(Map<Key,Definition> entries,long revision) {}
    private static volatile Snapshot snapshot=new Snapshot(Map.of(),0);
    private FacilityUpgradeDefinitions() {}
    public static long revision(){return snapshot.revision();}
    public static Definition get(ResourceLocation facility,int current){
        return snapshot.entries().get(new Key(facility,current+1));
    }

    @SubscribeEvent public static void reload(AddReloadListenerEvent event) {
        event.addListener(new SimpleJsonResourceReloadListener(new Gson(),"facility_upgrades") {
            @Override protected void apply(Map<ResourceLocation,JsonElement> files,ResourceManager manager,ProfilerFiller profiler) {
                Map<Key,Definition> next=new HashMap<>();
                for(var entry:files.entrySet()) {
                    ResourceLocation id=entry.getKey();
                    if(!DMZHideout.MOD_ID.equals(id.getNamespace()))continue;
                    try {
                        String[] path=id.getPath().split("/",-1);
                        if(path.length!=2 || !FacilityLevelRules.managedLevel(path[0])
                                || !Set.of("2","3").contains(path[1]))continue;
                        int target=Integer.parseInt(path[1]);
                        JsonObject root=entry.getValue().getAsJsonObject();
                        if(root.has("enabled")) {
                            var enabled=root.get("enabled");
                            if(!enabled.isJsonPrimitive() || !enabled.getAsJsonPrimitive().isBoolean())
                                throw new IllegalArgumentException("enabled must be boolean");
                            if(!enabled.getAsBoolean())continue;
                        }
                        int core=integer(root.get("minimum_core_tier"),target,5);
                        var profiles=root.getAsJsonArray("profiles");
                        if(profiles==null || profiles.size()<1 || profiles.size()>8)throw new IllegalArgumentException("Expected 1..8 profiles");
                        for(var raw:profiles) {
                            JsonObject profile=raw.getAsJsonObject();
                            boolean available=true;
                            if(profile.has("required_mods")) {
                                var mods=profile.getAsJsonArray("required_mods");
                                if(mods.size()>8)throw new IllegalArgumentException("Too many required mods");
                                for(var mod:mods) {
                                    if(!mod.isJsonPrimitive() || !mod.getAsJsonPrimitive().isString())
                                        throw new IllegalArgumentException("Expected mod ID");
                                    if(!dev.dmzhideout.compat.HealthModIdentity.isLoaded(mod.getAsString()))available=false;
                                }
                            }
                            if(!available)continue;
                            var materials=profile.getAsJsonArray("materials");
                            if(materials==null || materials.size()<1 || materials.size()>MAX_MATERIALS)
                                throw new IllegalArgumentException("Expected 1..4 materials");
                            List<Material> list=new ArrayList<>();
                            Set<Item> seen=new HashSet<>();
                            for(var element:materials) {
                                JsonObject row=element.getAsJsonObject();
                                JsonElement itemValue=row.get("item");
                                if(itemValue==null || !itemValue.isJsonPrimitive() || !itemValue.getAsJsonPrimitive().isString())
                                    throw new IllegalArgumentException("Expected item ID string");
                                ResourceLocation itemId=ResourceLocation.tryParse(itemValue.getAsString());
                                if(itemId==null || !ForgeRegistries.ITEMS.containsKey(itemId))throw new IllegalArgumentException("Unknown material");
                                Item item=ForgeRegistries.ITEMS.getValue(itemId);
                                if(item==null || item==Items.AIR || item==HideoutBlocks.CONSTRUCTION_HAMMER.get() || !seen.add(item))
                                    throw new IllegalArgumentException("Invalid or duplicate material");
                                int count=integer(row.get("count"),1,4096);
                                list.add(new Material(item,count));
                            }
                            next.put(new Key(new ResourceLocation(DMZHideout.MOD_ID,path[0]),target),
                                    new Definition(core,List.copyOf(list)));
                            break;
                        }
                    } catch(RuntimeException error) {
                        LogUtils.getLogger().error("Invalid facility upgrade {}: {}",id,error.toString());
                    }
                }
                snapshot=new Snapshot(Map.copyOf(next),snapshot.revision()+1);
            }
        });
    }

    private static int integer(JsonElement value,int min,int max) {
        if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Expected integer");
        int n=value.getAsBigDecimal().intValueExact();
        if(n<min || n>max)throw new IllegalArgumentException("Value outside allowed range");
        return n;
    }
}
