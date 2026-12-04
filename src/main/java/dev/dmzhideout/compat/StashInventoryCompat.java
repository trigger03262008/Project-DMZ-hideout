package dev.dmzhideout.compat;

import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import com.mojang.logging.LogUtils;

/** Optional Inventory bridge for bulk removal of native main-grid anchors. */
public final class StashInventoryCompat {
    private StashInventoryCompat(){}
    private static Method sync;
    private static boolean resolved;
    public static boolean available(){
        if(!ModList.get().isLoaded("dmzinventory"))return true;
        if(!resolved){
            resolved=true;
            try{
                sync=Class.forName("dev.dmzinventory.api.InventoryApi")
                        .getMethod("syncExternalStorage",ServerPlayer.class);
            }catch(ReflectiveOperationException|LinkageError e){
                LogUtils.getLogger().warn("DMZ Inventory bulk deposit sync API unavailable",e);
            }
        }
        return sync!=null;
    }
    public static void sync(ServerPlayer player){
        if(sync==null)return;
        try{sync.invoke(null,player);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            LogUtils.getLogger().warn("Stash bulk deposit committed; Inventory sync failed",e);
        }
    }
}
