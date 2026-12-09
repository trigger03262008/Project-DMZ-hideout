package dev.dmzhideout.construction;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ConstructionBlueprints {
    public record Cell(BlockPos offset, Block block) {}
    public record Blueprint(int minimumCoreTier, List<Cell> cells) {}
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Map<ResourceLocation, Blueprint> blueprints = Map.of();
    private ConstructionBlueprints() {}

    public static Blueprint forFacility(Block block) {
        return blueprints.get(ForgeRegistries.BLOCKS.getKey(block));
    }

    @SubscribeEvent public static void onReload(AddReloadListenerEvent event) {
        event.addListener(new SimpleJsonResourceReloadListener(new Gson(), "construction_blueprints") {
            @Override protected void apply(Map<ResourceLocation, JsonElement> files,
                                           ResourceManager manager, ProfilerFiller profiler) {
                Map<ResourceLocation, Blueprint> next = new HashMap<>();
                for (var entry : files.entrySet()) {
                    ResourceLocation id = entry.getKey();
                    if (!id.getNamespace().equals(DMZHideout.MOD_ID)) continue;
                    Block facility = ForgeRegistries.BLOCKS.getValue(id);
                    if (facility == null || !ConstructionCheck.isFacility(facility.defaultBlockState())) continue;
                    try {
                        JsonObject json = entry.getValue().getAsJsonObject();
                        if (json.has("enabled")) {
                            var enabled=json.get("enabled");
                            if(!enabled.isJsonPrimitive() || !enabled.getAsJsonPrimitive().isBoolean())
                                throw new IllegalArgumentException("enabled must be boolean");
                            if(!enabled.getAsBoolean()) continue;
                        }
                        int tier = json.has("minimum_core_tier") ? integer(json.get("minimum_core_tier")) : 1;
                        if (tier < 1 || tier > 5) throw new IllegalArgumentException("Invalid core tier");
                        var raw = json.getAsJsonArray("foundation");
                        if (raw.size() < 1 || raw.size() > 64) throw new IllegalArgumentException("Expected 1..64 cells");
                        Set<BlockPos> offsets = new HashSet<>();
                        List<Cell> cells = new ArrayList<>();
                        for (JsonElement el : raw) {
                            JsonObject cell = el.getAsJsonObject();
                            int x = integer(cell.get("x")), y = integer(cell.get("y")), z = integer(cell.get("z"));
                            if (x < -8 || x > 8 || z < -8 || z > 8 || y < -8 || y > -1)
                                throw new IllegalArgumentException("Offset out of bounds");
                            BlockPos offset = new BlockPos(x,y,z);
                            if (!offsets.add(offset)) throw new IllegalArgumentException("Duplicate offset");
                            ResourceLocation blockId = ResourceLocation.tryParse(cell.get("block").getAsString());
                            if (blockId == null || !ForgeRegistries.BLOCKS.containsKey(blockId))
                                throw new IllegalArgumentException("Unknown foundation block");
                            Block block = ForgeRegistries.BLOCKS.getValue(blockId);
                            if (block == null || block.defaultBlockState().isAir() || block==Blocks.STRUCTURE_VOID
                                    || block==dev.dmzhideout.block.HideoutBlocks.HIDEOUT_CORE.get()
                                    || ConstructionCheck.isFacility(block.defaultBlockState()))
                                throw new IllegalArgumentException("Invalid foundation block");
                            cells.add(new Cell(offset,block));
                        }
                        if (!offsets.contains(new BlockPos(0,-1,0)))
                            throw new IllegalArgumentException("Missing center support");
                        next.put(id,new Blueprint(tier,List.copyOf(cells)));
                    } catch (RuntimeException ex) {
                        LOG.error("Invalid construction blueprint {}: {}",id,ex.toString());
                    }
                }
                // Replace, never retain stale definitions after a reload or world change.
                blueprints = Map.copyOf(next);
            }
        });
    }

    private static int integer(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Expected integer");
        return value.getAsBigDecimal().intValueExact();
    }
}
