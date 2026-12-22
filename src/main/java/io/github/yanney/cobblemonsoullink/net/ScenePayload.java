package io.github.yanney.cobblemonsoullink.net;

import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Serveur → client : joue une scène par-dessus le jeu.
 *
 * @param kind     {@link #SIGN} (enseigne), {@link #VERSUS} (écran de duel) ou {@link #HALL} (Panthéon)
 * @param title    texte de l'enseigne ou titre du Panthéon
 * @param subtitle seconde ligne de l'enseigne
 * @param winners  Panthéon : nombre de gagnants, au début de {@code sides}
 * @param sides    les deux camps de l'écran de duel (un ou deux chacun), ou les gagnants puis les autres
 * @param mons     Panthéon : l'équipe du gagnant
 */
public record ScenePayload(int kind, Component title, Component subtitle, int winners, List<Side> sides, List<Mon> mons)
        implements CustomPacketPayload {
    public static final int SIGN = 0, VERSUS = 1, HALL = 2;
    /** Durée de l'écran de duel : le combat ne doit commencer qu'après. */
    public static final int VERSUS_TICKS = 84;

    /**
     * Un combattant.
     *
     * @param skin   apparence du champion (« cobblemonsoullink:pierre »), vide pour un joueur
     * @param team   taille de son équipe
     * @param faults paires perdues à cause d'un K.O. dans son camp
     */
    public record Side(String name, String skin, int team, int faults) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Side> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Side::name,
                ByteBufCodecs.STRING_UTF8, Side::skin,
                ByteBufCodecs.VAR_INT, Side::team,
                ByteBufCodecs.VAR_INT, Side::faults,
                Side::new);
    }

    /** Un Pokémon à dessiner ; {@code dex} vaut 0 pour une forme spéciale, qui n'a pas d'image. */
    public record Mon(Component name, ResourceLocation species, int dex, List<String> aspects, int level) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Mon> CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Mon::name,
                ResourceLocation.STREAM_CODEC, Mon::species,
                ByteBufCodecs.VAR_INT, Mon::dex,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Mon::aspects,
                ByteBufCodecs.VAR_INT, Mon::level,
                Mon::new);

        public boolean shiny() {
            return aspects.contains("shiny");
        }
    }

    public static final Type<ScenePayload> TYPE = new Type<>(CobblemonSoulLink.id("scene"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScenePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ScenePayload::kind,
            ComponentSerialization.STREAM_CODEC, ScenePayload::title,
            ComponentSerialization.STREAM_CODEC, ScenePayload::subtitle,
            ByteBufCodecs.VAR_INT, ScenePayload::winners,
            Side.CODEC.apply(ByteBufCodecs.list()), ScenePayload::sides,
            Mon.CODEC.apply(ByteBufCodecs.list()), ScenePayload::mons,
            ScenePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
