package io.github.yanney.cobblemonsoullink.arena;

import io.github.yanney.cobblemonsoullink.Show;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import io.github.yanney.cobblemonsoullink.net.ScenePayload;
import com.cobblemon.mod.common.battles.BattleRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Déroulement d'un combat, arène ou duel final : attendre le stade, y emmener les joueurs, montrer l'écran de duel,
 * lancer le combat, puis ramener chacun où il était. Sans stade, tout se passe sur place.
 */
public final class Matches {
    /** Numéro d'arène qui désigne le duel final. */
    private static final int DUEL = -1;
    /** Les joueurs restent un peu au stade après le combat ; après le duel, le temps du Panthéon. */
    private static final int STAY_TICKS = 100, STAY_AFTER_DUEL_TICKS = 260;
    /** Distance entre le centre du terrain et chaque camp, puis entre deux partenaires, en blocs. */
    private static final double HALF_FIELD = 4, HALF_PAIR = 1.5;
    /** Le terrain est dans le sens est-ouest : le premier camp regarde vers l'est. */
    private static final float EAST = -90, WEST = 90;

    private static boolean planned;
    private static int gym;
    /** Ticks restants de l'écran de duel, -1 = pas encore affiché. */
    private static int fightIn = -1;
    /** Ticks avant le retour des joueurs, -1 = aucun retour prévu. */
    private static int returnIn = -1;

    private Matches() {}

    /** Prochain combat de l'aventure : l'arène suivante, ou le duel final. Renvoie la raison d'un refus, sinon null. */
    public static Component next(MinecraftServer server) {
        int badges = LinkState.of(server).book().badges();
        return badges < Gyms.count() ? arena(server, badges) : duel(server);
    }

    public static Component arena(MinecraftServer server, int index) {
        return plan(server, index);
    }

    public static Component duel(MinecraftServer server) {
        return plan(server, DUEL);
    }

    /** Un combat est prévu ou en cours. */
    public static boolean busy() {
        return planned || ArenaBattle.battleId() != null || FinalDuel.battleId() != null;
    }

    private static Component plan(MinecraftServer server, int index) {
        if (busy()) return Component.translatable("soullink.arena_busy");
        Component refusal = check(server, index);
        if (refusal != null) return refusal;
        planned = true;
        gym = index;
        fightIn = -1;
        returnIn = -1;
        if (waitingForStadium(server)) {
            Stadium.prepare(server);
            broadcast(server, Component.translatable("soullink.stadium_wait").withStyle(ChatFormatting.GRAY));
        }
        return null;
    }

    private static Component check(MinecraftServer server, int index) {
        return index == DUEL ? FinalDuel.check(server) : ArenaBattle.check(server, index);
    }

    private static boolean waitingForStadium(MinecraftServer server) {
        return Stadium.available() && !Stadium.ready(server);
    }

    public static void tick(MinecraftServer server) {
        if (planned) {
            if (fightIn > 0) fightIn--;
            else if (fightIn == 0) fight(server);
            else if (!waitingForStadium(server)) enter(server);
            else if (server.getTickCount() % 20 == 0) {
                Component text = Component.translatable("soullink.stadium_progress", Stadium.percent());
                for (ServerPlayer p : server.getPlayerList().getPlayers()) p.displayClientMessage(text, true);
            }
            return;
        }
        if (busy()) return;
        if (returnIn > 0) returnIn--;
        // Vérifié en continu : un joueur parti en plein combat est ramené à sa reconnexion.
        else if (server.getTickCount() % 10 == 0) sendBack(server);
    }

    private static void enter(MinecraftServer server) {
        Component refusal = check(server, gym);
        if (refusal != null) {
            cancel(server, refusal);
            return;
        }
        LinkBook book = LinkState.of(server).book();
        ServerPlayer a = server.getPlayerList().getPlayer(book.player(0)), b = server.getPlayerList().getPlayer(book.player(1));
        seat(server, a, b);
        if (gym == DUEL) {
            Show.versus(server, Component.translatable("soullink.duel_title"),
                    Component.translatable("soullink.duel_versus", a.getDisplayName(), b.getDisplayName()), List.of(Show.side(a), Show.side(b)));
        } else {
            List<Gyms.Champion> champions = Gyms.get(gym).champions();
            Show.versus(server, Component.translatable("soullink.arena_title", gym + 1),
                    Component.literal(champions.get(0).name() + " & " + champions.get(1).name()),
                    List.of(Show.side(a), Show.side(b), Show.side(champions.get(0)), Show.side(champions.get(1))));
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1f, 1.2f);
        fightIn = ScenePayload.VERSUS_TICKS;
    }

    private static void fight(MinecraftServer server) {
        planned = false;
        fightIn = -1;
        Component refusal = check(server, gym);
        if (refusal == null) {
            LinkBook book = LinkState.of(server).book();
            // Ils ont pu bouger pendant l'écran de duel.
            seat(server, server.getPlayerList().getPlayer(book.player(0)), server.getPlayerList().getPlayer(book.player(1)));
            refusal = gym == DUEL ? FinalDuel.start(server) : ArenaBattle.start(server, gym);
        }
        if (refusal != null) cancel(server, refusal);
    }

    private static void cancel(MinecraftServer server, Component reason) {
        planned = false;
        fightIn = -1;
        returnIn = 0;
        broadcast(server, reason.copy().withStyle(ChatFormatting.RED));
    }

    /** Met les deux joueurs en place : côte à côte pour une arène, face à face pour le duel. */
    private static void seat(MinecraftServer server, ServerPlayer a, ServerPlayer b) {
        if (!Stadium.available() || !Stadium.ready(server)) return;
        ServerLevel level = Stadium.level(server);
        Vec3 center = LinkState.of(server).stadium();
        boolean duel = gym == DUEL;
        place(a, level, center.add(-HALF_FIELD, 0, duel ? 0 : HALF_PAIR), EAST);
        place(b, level, duel ? center.add(HALF_FIELD, 0, 0) : center.add(-HALF_FIELD, 0, -HALF_PAIR), duel ? WEST : EAST);
    }

    private static void place(ServerPlayer p, ServerLevel level, Vec3 at, float yaw) {
        LinkState.of(p.server).rememberPlace(p);
        p.stopRiding();
        p.teleportTo(level, at.x, ArenaBattle.groundY(level, at), at.z, yaw, 0);
    }

    /** Le combat est terminé ou coupé : retour dans l'aventure après un moment. */
    static void finished() {
        returnIn = gym == DUEL ? STAY_AFTER_DUEL_TICKS : STAY_TICKS;
    }

    private static void sendBack(MinecraftServer server) {
        returnIn = -1;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (BattleRegistry.getBattleByParticipatingPlayer(p) == null) LinkState.of(server).bringBack(p);
        }
    }

    public static void reset() {
        planned = false;
        fightIn = -1;
        returnIn = -1;
        ArenaBattle.reset();
        FinalDuel.reset();
    }

    private static void broadcast(MinecraftServer server, Component text) {
        server.getPlayerList().broadcastSystemMessage(text, false);
    }
}
