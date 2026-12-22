package io.github.yanney.cobblemonsoullink.arena;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import io.github.yanney.cobblemonsoullink.Show;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Fin de l'aventure : les deux partenaires s'affrontent avec les paires qui leur restent, tous au même niveau.
 * Le combat se joue sur des copies soignées : personne n'y meurt pour de vrai.
 */
public final class FinalDuel {
    private static UUID battleId;

    private FinalDuel() {}

    public static void register() {
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, (Consumer<BattleVictoryEvent>) FinalDuel::onVictory);
    }

    public static UUID battleId() { return battleId; }

    /** Raison qui empêche de lancer le duel, ou null. */
    static Component check(MinecraftServer server) {
        LinkBook book = LinkState.of(server).book();
        if (!book.started()) return Component.translatable("soullink.not_started");
        if (book.badges() < Gyms.count()) return Component.translatable("soullink.duel_too_early", book.badges(), Gyms.count());
        ServerPlayer a = server.getPlayerList().getPlayer(book.player(0));
        ServerPlayer b = server.getPlayerList().getPlayer(book.player(1));
        if (a == null || b == null) return Component.translatable("soullink.need_both");
        for (ServerPlayer p : new ServerPlayer[]{a, b}) {
            if (BattleRegistry.getBattleByParticipatingPlayer(p) != null) return Component.translatable("soullink.in_battle", p.getDisplayName());
            if (Cobblemon.INSTANCE.getStorage().getParty(p).occupied() == 0) return Component.translatable("soullink.no_team", p.getDisplayName());
        }
        return null;
    }

    /** Lance le duel ; renvoie null s'il a démarré, sinon la raison du refus. */
    public static Component start(MinecraftServer server) {
        Component refusal = check(server);
        if (refusal != null) return refusal;
        LinkBook book = LinkState.of(server).book();
        ServerPlayer a = server.getPlayerList().getPlayer(book.player(0)), b = server.getPlayerList().getPlayer(book.player(1));
        int smallest = Math.min(Cobblemon.INSTANCE.getStorage().getParty(a).occupied(), Cobblemon.INSTANCE.getStorage().getParty(b).occupied());
        // En duo comme les autres combats, sauf s'il ne reste qu'un Pokémon à quelqu'un.
        BattleFormat base = smallest >= 2 ? BattleFormat.Companion.getGEN_9_DOUBLES() : BattleFormat.Companion.getGEN_9_SINGLES();
        BattleFormat format = base.copy(base.getMod(), base.getBattleType(), base.getRuleSet(), base.getGen(), SoulLinkConfig.get().duelLevel);
        BattleStartResult result = BattleBuilder.INSTANCE.pvp1v1(a, b, null, null, format, true, true);
        if (!(result instanceof SuccessfulBattleStart ok)) return Component.translatable("soullink.arena_error");
        battleId = ok.getBattle().getBattleId();
        return null;
    }

    private static void onVictory(BattleVictoryEvent event) {
        if (battleId == null || !battleId.equals(event.getBattle().getBattleId())) return;
        battleId = null;
        Matches.finished();
        MinecraftServer server = Cobblemon.INSTANCE.getImplementation().server();
        if (server == null) return;
        LinkBook book = LinkState.of(server).book();
        for (int slot = 0; slot < 2; slot++) {
            ServerPlayer p = server.getPlayerList().getPlayer(book.player(slot));
            if (p == null || event.getWinners().stream().noneMatch(actor -> actor.isForPlayer(p))) continue;
            Show.hall(server, p, server.getPlayerList().getPlayer(book.player(1 - slot)));
            server.getPlayerList().broadcastSystemMessage(Component.translatable("soullink.duel_won", p.getDisplayName()).withStyle(ChatFormatting.GOLD), false);
        }
    }

    /** Combat fini sans vainqueur (déconnexion, arrêt) : il peut être relancé. */
    public static void tick(MinecraftServer server) {
        if (battleId == null || BattleRegistry.getBattle(battleId) != null) return;
        battleId = null;
        Matches.finished();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("soullink.arena_interrupted").withStyle(ChatFormatting.YELLOW), false);
    }

    public static void reset() {
        battleId = null;
    }
}
