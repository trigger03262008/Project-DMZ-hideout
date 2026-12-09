package dev.dmzhideout.construction;

import com.mojang.logging.LogUtils;
import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.zone.SafeZoneSavedData;
import dev.dmzhideout.zone.CoreOwnership;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Console-only readback in a copied CI world. No mutation of saved accounts. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HideoutRestartSmoke {
    private HideoutRestartSmoke(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("dmzhideout.restartSmoke"))return;
        event.getDispatcher().register(Commands.literal("dmzhideout_ci_restart_smoke")
                .requires(s->s.hasPermission(4)&&s.getEntity()==null&&s.getServer().isDedicatedServer())
                .executes(ctx->{
                    try{
                        verify(ctx.getSource().getLevel());
                        ctx.getSource().sendSuccess(()->Component.literal("HIDEOUT_RESTART_SMOKE_PASS core=ok enrollment=ok stash=ok player_inventory=ok"),false);
                        return 1;
                    }catch(Exception|LinkageError e){LogUtils.getLogger().error("HIDEOUT_RESTART_SMOKE_FAIL",e);return 0;}
                }));
    }
    private static void require(boolean ok,String detail){if(!ok)throw new IllegalStateException(detail);}
    private static void verify(ServerLevel level)throws java.io.IOException{
        var root=level.getServer().getWorldPath(LevelResource.ROOT);
        var expected=NbtIo.readCompressed(root.resolve("hideout-qa-expected.dat").toFile());
        require("hideout-rc4".equals(expected.getString("Fixture")),"fixture marker");
        var owner=expected.getUUID("Owner");
        BlockPos core=BlockPos.of(expected.getLong("Core")),stashPos=BlockPos.of(expected.getLong("Stash")),
                med=BlockPos.of(expected.getLong("Med")),salvage=BlockPos.of(expected.getLong("Salvage"));
        for(var pos:java.util.List.of(core,stashPos,med,salvage))level.getChunkAt(pos);
        var zone=SafeZoneSavedData.of(level).coreAt(level,core);
        require(zone!=null&&CoreOwnership.personalKey(owner).equals(zone.ownerKey())
                &&zone.size().tier()==expected.getInt("CoreTier")&&zone.size().horizontal()==expected.getInt("Horizontal")
                &&zone.size().vertical()==expected.getInt("Vertical")&&level.getBlockState(core).is(HideoutBlocks.HIDEOUT_CORE.get()),"core roundtrip");
        var data=FacilityConstructionData.of(level);
        ResourceLocation medId=new ResourceLocation("dmzhideout","med_station"),salvageId=new ResourceLocation("dmzhideout","salvage_workbench");
        require(level.getBlockState(med).is(HideoutBlocks.MED_STATION.get())&&data.matches(med,medId)&&data.tier(med,medId)==2
                &&expected.getUUID("MedIdentity").equals(data.identity(med,medId)),"medical tier and identity");
        require(level.getBlockState(salvage).is(HideoutBlocks.SALVAGE_WORKBENCH.get())&&data.matches(salvage,salvageId)&&data.tier(salvage,salvageId)==1
                &&expected.getUUID("SalvageIdentity").equals(data.identity(salvage,salvageId)),"salvage enrollment");
        require(level.getBlockEntity(stashPos) instanceof StashBlockEntity,"stash exists");
        var stash=(StashBlockEntity)level.getBlockEntity(stashPos);
        require(stash.tier()==1&&stash.isLocked(2)&&stash.saveWithoutMetadata().getUUID("Owner").equals(owner)
                &&stash.storage().serializeNBT().equals(expected.getCompound("StashItems")),"stash exact NBT");
        var playerFile=root.resolve("playerdata").resolve(owner+".dat");
        CompoundTag player=java.nio.file.Files.isRegularFile(playerFile)?NbtIo.readCompressed(playerFile.toFile()):
                NbtIo.readCompressed(root.resolve("level.dat").toFile()).getCompound("Data").getCompound("Player");
        require(player.hasUUID("UUID")&&owner.equals(player.getUUID("UUID")),"saved player identity");
        require(player.getList("Inventory",Tag.TAG_COMPOUND).equals(expected.getList("Inventory",Tag.TAG_COMPOUND)),"saved player inventory exact NBT");
    }
}
