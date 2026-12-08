package dev.dmzhideout.compat;

import dev.dmzhideout.construction.FacilityLevels;
import dev.dmzhideout.construction.FacilityServiceLevels;
import dev.dmzhideout.block.HideoutBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** Optional Loot bridge, matching its salvage-before-repair dispatch order. */
public final class SalvageCompat {
    private SalvageCompat() {}

    public static boolean use(ServerPlayer player,BlockPos pos) {
        if(!ModList.get().isLoaded("dmzloot") || !player.serverLevel().hasChunkAt(pos)
                || !player.serverLevel().getBlockState(pos).is(HideoutBlocks.SALVAGE_WORKBENCH.get())
                || player.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>64) return false;
        int tier=FacilityLevels.operationalTier(player,pos);
        if(tier<1)return false;
        try {
            Class<?> api=Class.forName("dev.dmzloot.api.LootApi");
            ItemStack held=player.getMainHandItem();
            boolean salvage=Boolean.TRUE.equals(api.getMethod("salvageable",ItemStack.class).invoke(null,held));
            if(!salvage && !held.isEmpty()) {
                Class<?> lootItem=Class.forName("dev.dmzloot.item.LootItem");
                if(lootItem.isInstance(held.getItem())) {
                    Object definition=lootItem.getMethod("definition").invoke(held.getItem());
                    if(Boolean.TRUE.equals(definition.getClass().getMethod("tool").invoke(definition))) {
                        int toolTier=((Number)definition.getClass().getMethod("tier").invoke(definition)).intValue();
                        if(!FacilityServiceLevels.allowsRepair(tier,toolTier)) {
                            int required=FacilityServiceLevels.requiredRepairTier(toolTier);
                            player.displayClientMessage(Component.translatable("message.dmzhideout.salvage.repair_level",required),true);
                            return true; // handled, never dispatch repair
                        }
                    }
                }
            }
            return Boolean.TRUE.equals(api.getMethod("useWorkbench",ServerPlayer.class,BlockPos.class).invoke(null,player,pos));
        } catch(ReflectiveOperationException|LinkageError|RuntimeException error) {
            com.mojang.logging.LogUtils.getLogger().error("Loot facility compatibility failure",error);
            return false;
        }
    }
}
