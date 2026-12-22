package io.github.yanney.cobblemonsoullink.net;

import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Client → serveur : enregistre les réglages du menu ({@code keys} / {@code values}), puis commence
 * une aventure, lance le combat suivant ou ne fait rien de plus selon {@code action}.
 */
public record MenuPayload(int action, List<String> keys, List<Integer> values) implements CustomPacketPayload {
    public static final int SAVE = 0;
    public static final int START = 1;
    /** Prochaine arène, ou duel final quand toutes sont battues. */
    public static final int NEXT_FIGHT = 2;

    private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> STRINGS =
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).cast();
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Integer>> INTS =
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).cast();

    public static final Type<MenuPayload> TYPE = new Type<>(CobblemonSoulLink.id("menu"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MenuPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MenuPayload::action,
            STRINGS, MenuPayload::keys,
            INTS, MenuPayload::values,
            MenuPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
