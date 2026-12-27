package dev.dmzhideout.network;

import dev.dmzhideout.DMZHideout;
import dev.dmzhideout.block.StashBlockEntity;
import dev.dmzhideout.compat.MedicalCompat;
import dev.dmzhideout.compat.TradingCompat;
import dev.dmzhideout.menu.StashMenu;
import dev.dmzhideout.menu.MedMenu;
import dev.dmzhideout.menu.TradeMenu;
import java.util.Optional;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.PacketDistributor;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Client sends intentions; server verifies open menu, proximity, block and owner. */
public final class HideoutNetwork {
    // Stash container data layout changed; require matched client/server.
    private static final String VERSION = "9";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DMZHideout.MOD_ID, "facilities"),
            () -> VERSION, VERSION::equals, VERSION::equals);
    public enum Action {
        STASH_QUERY, STASH_NEXT, STASH_PREV, STASH_SORT, STASH_FILTER, STASH_LOCK,
        STASH_SCROLL, STASH_SCROLL_TO,
        STASH_TOGGLE, STASH_UPGRADE,
        MED_HEAL, MED_CRAFT, TRADE_QUERY, TRADE_NEXT, TRADE_PREV, TRADE_BUY, TRADE_SELL,
        TRADE_SELECT_TRADER, TRADE_SCROLL, TRADE_SCROLL_TO,
        TRADE_BASKET_ADD, TRADE_BASKET_REMOVE, TRADE_BATCH_SELL, STASH_VIEW_ACK, STASH_COMPACT, STASH_DEPOSIT
    }

    private HideoutNetwork() { }

    public static void init() {
        CHANNEL.registerMessage(0, Request.class, Request::encode, Request::decode,
                Request::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, RecipeCatalog.class,
                RecipeCatalog::encode,RecipeCatalog::decode,RecipeCatalog::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, MedStock.class,
                MedStock::encode,MedStock::decode,MedStock::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void request(Action action, BlockPos pos) {
        request(action, pos, "", "", false, false);
    }
    public static void request(Action action, BlockPos pos, String a) {
        request(action, pos, a, "", false, false);
    }
    public static void request(Action action, BlockPos pos, String a, String b,
                               boolean inputStash, boolean outputStash) {
        if (action == null || pos == null || a == null || b == null ||
                a.length() > 128 || b.length() > 128) return;
        CHANNEL.sendToServer(new Request(action, pos, a, b, inputStash, outputStash));
    }

    public static void sendRecipes(ServerPlayer player) {
        String json=dev.dmzhideout.med.MedRecipes.snapshot().toString();
        if(json.length()<=20000)
            CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new RecipeCatalog(json));
    }

    public static void sendMedStock(ServerPlayer player, BlockPos center) {
        String payload=dev.dmzhideout.med.MedRecipes.stashStock(player,center).toString();
        if(payload.length()<=20000)
            CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new MedStock(payload));
    }

    private record MedStock(String json) {
        static void encode(MedStock packet,FriendlyByteBuf buf) {
            buf.writeUtf(packet.json,20000);
        }
        static MedStock decode(FriendlyByteBuf buf) {
            return new MedStock(buf.readUtf(20000));
        }
        static void handle(MedStock packet,Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context context=supplier.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    ()->()->dev.dmzhideout.med.MedClientStock.update(
                            JsonParser.parseString(packet.json).getAsJsonObject())));
            context.setPacketHandled(true);
        }
    }

    private record RecipeCatalog(String json) {
        static void encode(RecipeCatalog packet,FriendlyByteBuf buf) {
            buf.writeUtf(packet.json,20000);
        }
        static RecipeCatalog decode(FriendlyByteBuf buf) {
            return new RecipeCatalog(buf.readUtf(20000));
        }
        static void handle(RecipeCatalog packet,Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context ctx=supplier.get();
            ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    ()->()->dev.dmzhideout.med.MedClientRecipes.update(
                            JsonParser.parseString(packet.json).getAsJsonArray())));
            ctx.setPacketHandled(true);
        }
    }

    private record Request(Action action, BlockPos pos, String a, String b,
                           boolean inputStash, boolean outputStash) {
        static void encode(Request r, FriendlyByteBuf buf) {
            buf.writeEnum(r.action);
            buf.writeBlockPos(r.pos);
            buf.writeUtf(r.a,128);
            buf.writeUtf(r.b,128);
            buf.writeBoolean(r.inputStash);
            buf.writeBoolean(r.outputStash);
        }
        static Request decode(FriendlyByteBuf buf) {
            return new Request(buf.readEnum(Action.class),buf.readBlockPos(),
                    buf.readUtf(128),buf.readUtf(128),buf.readBoolean(),buf.readBoolean());
        }
        static void handle(Request req, Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> {
                ServerPlayer player=context.getSender();
                if (player==null || !player.serverLevel().hasChunkAt(req.pos)) return;
                if (player.containerMenu instanceof StashMenu menu &&
                        menu.pos().equals(req.pos) && menu.stillValid(player)) {
                    StashBlockEntity stash = player.level().getBlockEntity(req.pos)
                            instanceof StashBlockEntity s ? s : null;
                    if (stash == null || !stash.canAccess(player)) return;
                    String[] stamp=req.b.split(":",-1);
                    if(stamp.length!=2)return;
                    int epoch;
                    try {
                        if(Integer.parseInt(stamp[0])!=menu.containerId)return;
                        epoch=Integer.parseInt(stamp[1]);
                    }catch(NumberFormatException invalid){return;}
                    switch (req.action) {
                        case STASH_VIEW_ACK -> menu.acknowledgeView(epoch);
                        case STASH_COMPACT -> {
                            int freed=menu.compact(player,epoch);
                            player.displayClientMessage(freed<0?
                                    Component.translatable("message.dmzhideout.stash.bulk_denied"):
                                    Component.translatable("message.dmzhideout.stash.compacted",freed),true);
                        }
                        case STASH_DEPOSIT -> {
                            int moved=menu.bulkDeposit(player,epoch);
                            player.displayClientMessage(moved==-2?
                                    Component.translatable("message.dmzhideout.stash.bulk_compat"):
                                    moved<0?Component.translatable("message.dmzhideout.stash.bulk_denied"):
                                    Component.translatable("message.dmzhideout.stash.deposited",moved),true);
                        }
                        case STASH_QUERY -> menu.search(req.a);
                        case STASH_NEXT -> menu.scroll(6);
                        case STASH_PREV -> menu.scroll(-6);
                        case STASH_SORT -> menu.sort();
                        case STASH_SCROLL, STASH_SCROLL_TO -> {
                            try {
                                int value=Integer.parseInt(req.a);
                                if(req.action==Action.STASH_SCROLL) menu.scroll(value);
                                else menu.scrollTo(value);
                            }catch(NumberFormatException ignored) { }
                        }
                        case STASH_FILTER -> menu.filter();
                        case STASH_LOCK -> {
                            try {
                                int n=Integer.parseInt(req.a);
                                if(menu.acceptsView(epoch))menu.toggleLock(player,n);
                            }catch(NumberFormatException ignored) { }
                        }
                        case STASH_TOGGLE -> {
                            if (!stash.toggleShared(player))
                                player.displayClientMessage(Component.literal(
                                        "共有にはスタッシュ所有者とチーム所属が必要です"),true);
                            menu.updated();
                        }
                        case STASH_UPGRADE -> {
                            boolean upgraded=stash.upgrade(player);
                            player.displayClientMessage(upgraded?
                                    Component.translatable("message.dmzhideout.stash.upgraded",stash.tier(),stash.capacity()):
                                    Component.translatable("message.dmzhideout.stash.upgrade_denied"),true);
                            menu.updated();
                        }
                        default -> { }
                    }
                } else if (player.containerMenu instanceof MedMenu menu &&
                        menu.pos().equals(req.pos) && menu.stillValid(player)) {
                    if (req.action == Action.MED_HEAL) {
                        boolean success=MedicalCompat.healAt(player,req.pos);
                        player.displayClientMessage(Component.literal(success ?
                                "メッドステーション：治療完了" :
                                "治療できません：症状・CASH・連携MOD・電力・給水・維持状態を確認してください"),true);
                        menu.broadcastChanges();
                    } else if (req.action == Action.MED_CRAFT) {
                        if(!dev.dmzhideout.med.MedRecipes.craft(player,req.pos,req.a,
                                req.inputStash,req.outputStash))
                            player.displayClientMessage(Component.literal(
                                    "製造不可：設備レベル・素材・収納先・電力・給水・維持状態を確認してください"),true);
                    }
                } else if (player.containerMenu instanceof TradeMenu menu &&
                        menu.pos().equals(req.pos) && menu.stillValid(player)) {
                    switch (req.action) {
                        case TRADE_QUERY -> menu.search(req.a);
                        case TRADE_NEXT -> menu.scroll(6);
                        case TRADE_PREV -> menu.scroll(-6);
                        case TRADE_SELECT_TRADER -> menu.selectTrader(player,req.a);
                        case TRADE_SCROLL, TRADE_SCROLL_TO -> {
                            try {
                                int number=Integer.parseInt(req.a);
                                if(req.action==Action.TRADE_SCROLL)menu.scroll(number);
                                else menu.scrollTo(number);
                            }catch(NumberFormatException ignored) { }
                        }
                        case TRADE_BASKET_ADD -> {
                            try {
                                menu.addToBasket(player,Integer.parseInt(req.a),req.b);
                            }catch(NumberFormatException ignored) { }
                        }
                        case TRADE_BASKET_REMOVE -> {
                            try {
                                menu.removeFromBasket(Integer.parseInt(req.a),
                                        "all".equals(req.b));
                            }catch(NumberFormatException ignored) { }
                        }
                        case TRADE_BATCH_SELL -> {
                            if(!menu.confirmSale(player))
                                player.displayClientMessage(Component.literal(
                                        "売却失敗：価格・在庫・ロックを確認してください"),true);
                        }
                        case TRADE_BUY, TRADE_SELL -> {
                            if (!TradingCompat.trade(player, req.pos, req.a, req.b,
                                    req.action==Action.TRADE_BUY,
                                    req.inputStash, req.outputStash))
                                player.displayClientMessage(Component.literal(
                                        "取引できません：CASH・物資・収納先を確認してください"),true);
                            menu.refresh();
                        }
                        default -> { }
                    }
                }
            });
            context.setPacketHandled(true);
        }
    }
}
