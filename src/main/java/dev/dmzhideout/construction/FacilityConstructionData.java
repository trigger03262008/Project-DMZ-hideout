package dev.dmzhideout.construction;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension enrollment records, independent of inventory or facility contents. */
public final class FacilityConstructionData extends SavedData {
    private final Map<BlockPos,ResourceLocation> built = new HashMap<>();
    private FacilityConstructionData() {}

    public static FacilityConstructionData of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FacilityConstructionData::load,
                FacilityConstructionData::new,"dmzhideout_construction");
    }

    static FacilityConstructionData load(CompoundTag root) {
        var data=new FacilityConstructionData();
        for(Tag entry:root.getList("Facilities",Tag.TAG_COMPOUND)) {
            CompoundTag row=(CompoundTag)entry;
            if(!row.contains("Pos",Tag.TAG_LONG) || !row.contains("Block",Tag.TAG_STRING)) continue;
            ResourceLocation block=ResourceLocation.tryParse(row.getString("Block"));
            if(block!=null && block.getNamespace().equals("dmzhideout")
                    && java.util.Set.of("stash","med_station","trading_center","salvage_workbench").contains(block.getPath()))
                data.built.putIfAbsent(BlockPos.of(row.getLong("Pos")),block);
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag root) {
        ListTag rows=new ListTag();
        built.forEach((pos,block)->{
            CompoundTag row=new CompoundTag();
            row.putLong("Pos",pos.asLong());
            row.putString("Block",block.toString());
            rows.add(row);
        });
        root.put("Facilities",rows);
        return root;
    }

    boolean matches(BlockPos pos,ResourceLocation block) {
        return block!=null && block.equals(built.get(pos));
    }

    void enroll(BlockPos pos,ResourceLocation block) {
        if(block!=null && !block.equals(built.put(pos.immutable(),block))) setDirty();
    }

    public void remove(BlockPos pos) {
        if(built.remove(pos)!=null) setDirty();
    }
}
