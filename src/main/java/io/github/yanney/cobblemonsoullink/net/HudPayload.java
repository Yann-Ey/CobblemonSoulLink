package io.github.yanney.cobblemonsoullink.net;

import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import io.github.yanney.cobblemonsoullink.arena.Gyms;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Ce que le HUD affiche : les deux joueurs, les badges gagnés, les paires en vie et les paires perdues. */
public record HudPayload(List<UUID> players, List<String> gyms, int badges, int alive, int dead) implements CustomPacketPayload {
    public static final HudPayload EMPTY = new HudPayload(List.of(), List.of(), 0, 0, 0);
    public static final Type<HudPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CobblemonSoulLink.MOD_ID, "hud"));
    private static final StreamCodec<RegistryFriendlyByteBuf, HudPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(2)), HudPayload::players,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), HudPayload::gyms,
            ByteBufCodecs.VAR_INT, HudPayload::badges,
            ByteBufCodecs.VAR_INT, HudPayload::alive,
            ByteBufCodecs.VAR_INT, HudPayload::dead,
            HudPayload::new);
    private static final int CHECK_EVERY_TICKS = 5;

    private static HudPayload last = EMPTY;

    public static void register() {
        PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.player, of(server)));
    }

    /** Envoie le HUD à tout le monde dès que quelque chose a changé. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_EVERY_TICKS != 0) return;
        HudPayload now = of(server);
        if (now.equals(last)) return;
        last = now;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player, now);
    }

    public static void reset() {
        last = EMPTY;
    }

    private static void send(ServerPlayer player, HudPayload payload) {
        if (ServerPlayNetworking.canSend(player, TYPE)) ServerPlayNetworking.send(player, payload);
    }

    private static HudPayload of(MinecraftServer server) {
        LinkBook book = LinkState.of(server).book();
        if (!book.started()) return EMPTY;
        int alive = 0, dead = 0;
        for (LinkBook.Pair pair : book.pairs()) {
            if (pair.dead()) dead++;
            else if (pair.complete()) alive++;
        }
        return new HudPayload(List.of(book.player(0), book.player(1)), Gyms.types(), book.badges(), alive, dead);
    }

    @Override
    public Type<HudPayload> type() {
        return TYPE;
    }
}
