package dev.dmzhideout.zone;

import dev.dmzhideout.DMZHideout;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Read-only status and explicit voluntary personal-to-team transfer. */
@Mod.EventBusSubscriber(modid = DMZHideout.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HideoutCommands {
    private HideoutCommands() { }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hideout")
                .then(Commands.literal("status").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    SafeZoneSavedData data = SafeZoneSavedData.of(player.serverLevel());
                    SafeZoneSavedData.Zone home = data.activeCore(player);
                    SafeZoneSavedData.Zone personal = data.personalCore(player);
                    SafeZoneSavedData.Zone here = data.at(player.serverLevel(), player.blockPosition());
                    if (home == null) player.sendSystemMessage(Component.translatable("message.dmzhideout.status.no_home"));
                    else sendHome(player, "message.dmzhideout.status.home", home);
                    if (personal != null && !personal.equals(home))
                        sendHome(player, "message.dmzhideout.status.personal", personal);
                    player.sendSystemMessage(Component.translatable(here == null
                            ? "message.dmzhideout.status.wilderness" : data.isOwner(player, here)
                            ? "message.dmzhideout.status.friendly" : "message.dmzhideout.status.foreign"));
                    return 1;
                }))
                .then(Commands.literal("share")
                    .executes(ctx -> share(ctx.getSource().getPlayerOrException(), false))
                    .then(Commands.literal("confirm").executes(ctx ->
                            share(ctx.getSource().getPlayerOrException(), true)))));
    }

    private static void sendHome(ServerPlayer player, String key, SafeZoneSavedData.Zone home) {
        player.sendSystemMessage(Component.translatable(key, home.dimension(), home.center().toShortString(),
                home.size().tier(), home.size().horizontal(), home.size().vertical()));
    }

    private static int share(ServerPlayer player, boolean confirmed) {
        SafeZoneSavedData data = SafeZoneSavedData.of(player.serverLevel());
        var core = data.personalCore(player);
        if (player.getTeam() == null || core == null || data.activeCore(player) != null) {
            player.sendSystemMessage(Component.translatable("message.dmzhideout.share.unavailable"));
            return 0;
        }
        if (!confirmed) {
            player.sendSystemMessage(Component.translatable("message.dmzhideout.share.preview",
                    player.getTeam().getName(), core.center().toShortString()));
            return 1;
        }
        if (!data.sharePersonalCore(player, core)) {
            player.sendSystemMessage(Component.translatable("message.dmzhideout.share.denied"));
            return 0;
        }
        player.sendSystemMessage(Component.translatable("message.dmzhideout.share.success", player.getTeam().getName()));
        return 1;
    }
}
