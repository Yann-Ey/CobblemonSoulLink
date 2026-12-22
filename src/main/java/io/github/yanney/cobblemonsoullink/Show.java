package io.github.yanney.cobblemonsoullink;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonsoullink.arena.Gyms;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import io.github.yanney.cobblemonsoullink.net.ScenePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Les grands moments montrés aux joueurs : enseigne, écran de duel et Panthéon.
 * Un client sans le mod reçoit un titre de Minecraft à la place.
 */
public final class Show {
    private Show() {}

    /** Enseigne qui tombe du haut de l'écran. */
    public static void sign(MinecraftServer server, Component title, Component subtitle) {
        send(server, new ScenePayload(ScenePayload.SIGN, title, subtitle, 0, List.of(), List.of()));
    }

    /** Écran de duel, un ou deux combattants par camp ; compter {@link ScenePayload#VERSUS_TICKS} avant le combat. */
    public static void versus(MinecraftServer server, Component title, Component subtitle, List<ScenePayload.Side> sides) {
        send(server, new ScenePayload(ScenePayload.VERSUS, title.copy().withStyle(ChatFormatting.RED), subtitle, 0, sides, List.of()));
    }

    /** Panthéon : le vainqueur du duel final, son équipe et les scores des deux partenaires. */
    public static void hall(MinecraftServer server, ServerPlayer winner, ServerPlayer loser) {
        List<ScenePayload.Side> sides = new ArrayList<>(List.of(side(winner)));
        if (loser != null) sides.add(side(loser));
        List<ScenePayload.Mon> team = new ArrayList<>();
        for (Pokemon pokemon : Cobblemon.INSTANCE.getStorage().getParty(winner)) team.add(mon(pokemon));
        send(server, new ScenePayload(ScenePayload.HALL, Component.translatable("soullink.duel_won", winner.getDisplayName())
                .withStyle(ChatFormatting.GOLD), Component.empty(), 1, sides, team));
    }

    public static ScenePayload.Side side(ServerPlayer p) {
        LinkBook book = LinkState.of(p.server).book();
        int slot = book.slotOf(p.getUUID());
        int faults = (int) book.pairs().stream().filter(pair -> pair.dead() && pair.fallen() == slot).count();
        return new ScenePayload.Side(p.getGameProfile().getName(), "", Cobblemon.INSTANCE.getStorage().getParty(p).occupied(), faults);
    }

    public static ScenePayload.Side side(Gyms.Champion champion) {
        return new ScenePayload.Side(champion.name(), champion.skin() == null ? "" : champion.skin(), champion.team().size(), 0);
    }

    private static ScenePayload.Mon mon(Pokemon pokemon) {
        boolean normal = pokemon.getForm().getName().equals(pokemon.getSpecies().getStandardForm().getName());
        return new ScenePayload.Mon(pokemon.getDisplayName(false), pokemon.getSpecies().getResourceIdentifier(),
                normal ? pokemon.getSpecies().getNationalPokedexNumber() : 0, List.copyOf(pokemon.getAspects()), pokemon.getLevel());
    }

    private static void send(MinecraftServer server, ScenePayload scene) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, ScenePayload.TYPE)) {
                ServerPlayNetworking.send(p, scene);
                continue;
            }
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 10));
            p.connection.send(new ClientboundSetSubtitleTextPacket(scene.subtitle()));
            p.connection.send(new ClientboundSetTitleTextPacket(scene.title()));
        }
    }
}
