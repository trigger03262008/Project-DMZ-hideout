package dev.dmzhideout.construction;

import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.HideoutBlocks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** Short-lived, private particle preview. No persistent state or custom packets. */
@Mod.EventBusSubscriber(modid=DMZHideout.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ConstructionPreview {
    private static final long DURATION = 120;
    private static final int INTERVAL = 20;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final DustParticleOptions GREEN = dust(.15f,.95f,.35f);
    private static final DustParticleOptions YELLOW = dust(1f,.8f,.1f);
    private static final DustParticleOptions RED = dust(1f,.15f,.12f);
    private static final DustParticleOptions BLUE = dust(.25f,.65f,1f);
    private record Session(ServerLevel level, BlockPos target, Block facility, long started) {}
    private ConstructionPreview() {}

    private static DustParticleOptions dust(float r,float g,float b) {
        return new DustParticleOptions(new Vector3f(r,g,b),1.2f);
    }

    static void clear(ServerPlayer player) { SESSIONS.remove(player.getUUID()); }

    static void start(ServerPlayer player,ServerLevel level,BlockPos target,Block facility) {
        var blueprint=ConstructionBlueprints.forFacility(facility);
        Session previous=SESSIONS.get(player.getUUID());
        // Rate limit repeated clicks without introducing inventory or world changes.
        if(previous!=null && previous.level()==level && level.getGameTime()-previous.started()<10) return;
        clear(player);
        if (!near(player,target) || ConstructionCheck.checkAccess(level,player,target,blueprint)
                != ConstructionCheck.Result.READY) return;
        Session session=new Session(level,target.immutable(),facility,level.getGameTime());
        SESSIONS.put(player.getUUID(),session);
        draw(player,session,blueprint);
        Map<Block,Integer> missing=new LinkedHashMap<>();
        for(var cell:blueprint.cells()) {
            if(!level.getBlockState(target.offset(cell.offset())).is(cell.block()))
                missing.merge(cell.block(),1,Integer::sum);
        }
        player.sendSystemMessage(Component.translatable("message.dmzhideout.construction.legend"));
        if (!missing.isEmpty()) {
            var line=Component.translatable("message.dmzhideout.construction.requirements");
            int count=0;
            for(var entry:missing.entrySet()) {
                if(count++>0) line.append(", ");
                line.append(entry.getKey().getName()).append(" ×"+entry.getValue());
            }
            player.sendSystemMessage(line);
        }
    }

    private static boolean near(ServerPlayer player,BlockPos target) {
        return player.distanceToSqr(target.getX()+.5,target.getY()+.5,target.getZ()+.5)<=144;
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Session session=SESSIONS.get(player.getUUID());
        if(session==null) return;
        ServerLevel level=player.serverLevel();
        long age=level.getGameTime()-session.started();
        if(level!=session.level() || age<0 || age>=DURATION || !player.isAlive()
                || !player.getMainHandItem().is(HideoutBlocks.CONSTRUCTION_HAMMER.get())
                || !near(player,session.target())) { clear(player); return; }
        if(age%INTERVAL!=0) return;
        var blueprint=ConstructionBlueprints.forFacility(session.facility());
        if(ConstructionCheck.checkAccess(level,player,session.target(),blueprint)
                != ConstructionCheck.Result.READY) { clear(player); return; }
        draw(player,session,blueprint);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    private static void draw(ServerPlayer player,Session session,ConstructionBlueprints.Blueprint blueprint) {
        ServerLevel level=session.level();
        BlockPos target=session.target();
        for(var cell:blueprint.cells()) {
            BlockPos pos=target.offset(cell.offset());
            var state=level.getBlockState(pos);
            var status=PreviewCell.classify(state.is(cell.block()),state.isAir());
            DustParticleOptions particle=switch(status) {
                case CORRECT -> GREEN;
                case MISSING -> YELLOW;
                case WRONG -> RED;
            };
            // One small burst above the cell; missing blocks get a visible floating marker.
            marker(level,player,pos,particle);
        }
        var state=level.getBlockState(target);
        marker(level,player,target,state.is(session.facility())?GREEN:state.isAir()?BLUE:RED);
    }

    private static void marker(ServerLevel level,ServerPlayer player,BlockPos pos,DustParticleOptions dust) {
        level.sendParticles(player,dust,false,pos.getX()+.5,pos.getY()+1.08,pos.getZ()+.5,
                8,.26,.035,.26,0);
    }
}
