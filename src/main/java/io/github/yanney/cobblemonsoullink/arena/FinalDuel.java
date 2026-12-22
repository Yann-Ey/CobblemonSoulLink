package io.github.yanney.cobblemonsoullink.arena;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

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

    /** Lance le duel ; renvoie null s'il a démarré, sinon la raison du refus. */
    public static Component start(MinecraftServer server) {
        LinkBook book = LinkState.of(server).book();
        if (!book.started()) return Component.translatable("soullink.not_started");
        if (book.badges() < Gyms.count()) return Component.translatable("soullink.duel_too_early", book.badges(), Gyms.count());
        ServerPlayer a = server.getPlayerList().getPlayer(book.player(0));
        ServerPlayer b = server.getPlayerList().getPlayer(book.player(1));
        if (a == null || b == null) return Component.translatable("soullink.need_both");
        int smallest = 6;
        for (ServerPlayer p : new ServerPlayer[]{a, b}) {
            if (BattleRegistry.getBattleByParticipatingPlayer(p) != null) return Component.translatable("soullink.in_battle", p.getDisplayName());
            int size = Cobblemon.INSTANCE.getStorage().getParty(p).occupied();
            if (size == 0) return Component.translatable("soullink.no_team", p.getDisplayName());
            smallest = Math.min(smallest, size);
        }
        // En duo comme les autres combats, sauf s'il ne reste qu'un Pokémon à quelqu'un.
        BattleFormat base = smallest >= 2 ? BattleFormat.Companion.getGEN_9_DOUBLES() : BattleFormat.Companion.getGEN_9_SINGLES();
        BattleFormat format = base.copy(base.getMod(), base.getBattleType(), base.getRuleSet(), base.getGen(), SoulLinkConfig.get().duelLevel);
        BattleStartResult result = BattleBuilder.INSTANCE.pvp1v1(a, b, null, null, format, true, true);
        if (!(result instanceof SuccessfulBattleStart ok)) return Component.translatable("soullink.arena_error");
        battleId = ok.getBattle().getBattleId();
        announce(server, Component.translatable("soullink.duel_title").withStyle(ChatFormatting.RED),
                Component.translatable("soullink.duel_versus", a.getDisplayName(), b.getDisplayName()));
        return null;
    }

    private static void onVictory(BattleVictoryEvent event) {
        if (battleId == null || !battleId.equals(event.getBattle().getBattleId())) return;
        battleId = null;
        MinecraftServer server = Cobblemon.INSTANCE.getImplementation().server();
        if (server == null) return;
        for (BattleActor actor : event.getWinners()) {
            Component winner = actor.getName();
            announce(server, Component.translatable("soullink.duel_won_title").withStyle(ChatFormatting.GOLD), winner);
            server.getPlayerList().broadcastSystemMessage(Component.translatable("soullink.duel_won", winner).withStyle(ChatFormatting.GOLD), false);
        }
    }

    public static void reset() {
        battleId = null;
    }

    private static void announce(MinecraftServer server, Component title, Component subtitle) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1f, 1.2f);
        }
    }
}
