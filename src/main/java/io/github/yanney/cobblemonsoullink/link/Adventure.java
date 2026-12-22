package io.github.yanney.cobblemonsoullink.link;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonsoullink.Show;
import io.github.yanney.cobblemonsoullink.arena.Matches;
import io.github.yanney.cobblemonsoullink.arena.Stadium;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Début d'une aventure, depuis le menu ou la commande. */
public final class Adventure {
    /** Zone des starters : ils forment la première paire. */
    static final String STARTER_ZONE = "cobblemonsoullink:starter";

    private Adventure() {}

    /** Efface l'aventure précédente et en commence une. Renvoie la raison d'un refus, sinon null. */
    public static Component start(MinecraftServer server, ServerPlayer a, ServerPlayer b) {
        if (a == null || b == null || a == b) return Component.translatable("soullink.need_two");
        if (Matches.busy()) return Component.translatable("soullink.arena_busy");
        LinkState state = LinkState.of(server);
        state.book().start(a.getUUID(), b.getUUID());
        state.setDirty();
        // Le starter est souvent choisi avant de lancer l'aventure.
        linkTeams(a, b);
        Stadium.prepare(server);
        Show.sign(server, Component.translatable("soullink.started_title").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.empty().append(a.getDisplayName()).append(" & ").append(b.getDisplayName()));
        server.getPlayerList().broadcastSystemMessage(Component.translatable("soullink.started",
                a.getDisplayName(), b.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        if (Stadium.missing()) a.sendSystemMessage(Component.translatable("soullink.stadium_missing").withStyle(ChatFormatting.GRAY));
        return null;
    }

    /** Lie les deux équipes actuelles place par place ; les Pokémon déjà liés ne changent pas. */
    public static void linkTeams(ServerPlayer... players) {
        for (ServerPlayer p : players) {
            for (int i = 0; i < 6; i++) {
                Pokemon pokemon = Cobblemon.INSTANCE.getStorage().getParty(p).get(i);
                if (pokemon != null) LinkEvents.capture(p, pokemon, i == 0 ? STARTER_ZONE : "cobblemonsoullink:place_" + (i + 1));
            }
        }
    }
}
