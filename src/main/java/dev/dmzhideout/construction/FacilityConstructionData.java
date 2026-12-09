package dev.dmzhideout.construction;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension enrollment records, independent of inventory or facility contents. */
public final class FacilityConstructionData extends SavedData {
    private record Entry(ResourceLocation block,int tier,UUID identity) {}
    private final Map<BlockPos,Entry> built = new HashMap<>();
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
                data.built.putIfAbsent(BlockPos.of(row.getLong("Pos")),
                        new Entry(block,FacilityLevelRules.managedLevel(block.getPath())
                                && row.contains("FacilityTier",Tag.TAG_INT)
                                ? FacilityLevelRules.normalize(row.getInt("FacilityTier")) : FacilityLevelRules.INITIAL,
                                row.hasUUID("Identity") ? row.getUUID("Identity") : UUID.randomUUID()));
            if(block!=null && !row.hasUUID("Identity")) data.setDirty();
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag root) {
        ListTag rows=new ListTag();
        built.forEach((pos,entry)->{
            CompoundTag row=new CompoundTag();
            row.putLong("Pos",pos.asLong());
            row.putString("Block",entry.block().toString());
            row.putUUID("Identity",entry.identity());
            if(FacilityLevelRules.managedLevel(entry.block().getPath())) row.putInt("FacilityTier",entry.tier());
            rows.add(row);
        });
        root.put("Facilities",rows);
        return root;
    }

    boolean matches(BlockPos pos,ResourceLocation block) {
        Entry entry=built.get(pos);
        return block!=null && entry!=null && block.equals(entry.block());
    }

    void enroll(BlockPos pos,ResourceLocation block) {
        // Repeated enrollment must never reset an upgraded facility.
        if(block!=null && !matches(pos,block)) {
            built.put(pos.immutable(),new Entry(block,FacilityLevelRules.INITIAL,UUID.randomUUID()));
            setDirty();
        }
    }

    /** Read-only identity of this enrollment; recreated on ordinary removal and registration. */
    public UUID identity(BlockPos pos,ResourceLocation block) {
        return matches(pos,block) ? built.get(pos).identity() : null;
    }

    int tier(BlockPos pos,ResourceLocation block) {
        return matches(pos,block) ? built.get(pos).tier() : FacilityLevelRules.INITIAL;
    }

    /** Internal compare-and-set for future server-side paid upgrade transactions. */
    boolean advance(BlockPos pos,ResourceLocation block,UUID identity,int expected,int next,int coreTier) {
        if(!UpgradePanelRules.sameEnrollment(identity,identity(pos,block)) || !FacilityLevelRules.managedLevel(block.getPath())
                || !FacilityLevelRules.canAdvance(built.get(pos).tier(),expected,next,coreTier)) return false;
        built.put(pos.immutable(),new Entry(block,next,identity));
        setDirty();
        return true;
    }

    public void remove(BlockPos pos) {
        if(built.remove(pos)!=null) setDirty();
    }
}
