package io.github.yanney.cobblemonsoullink.arena;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.api.storage.party.NPCPartyStore;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleSide;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Combat d'arène : les deux joueurs contre deux champions, un Pokémon actif chacun.
 * Cobblemon n'a pas de raccourci pour ce cas (BattleBuilder ne fait que joueurs contre joueurs, ou un joueur
 * contre un PNJ) : on construit les deux camps nous-mêmes et on les donne à BattleRegistry.
 */
public final class ArenaBattle {
    private static final ResourceLocation NPC_CLASS = ResourceLocation.fromNamespaceAndPath("cobblemon", "standard");
    /** Distance entre les joueurs et les champions, en blocs. */
    private static final double DISTANCE = 8;
    /** Recherche du sol sous les champions, en blocs vers le haut et vers le bas. */
    private static final int GROUND_SEARCH = 5;

    private static UUID battleId;
    private static int gym = -1;
    private static final List<NPCEntity> champions = new ArrayList<>();

    private ArenaBattle() {}

    public static void register() {
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, (Consumer<BattleVictoryEvent>) ArenaBattle::onVictory);
    }

    public static UUID battleId() { return battleId; }

    /** Lance l'arène ; renvoie null si le combat a démarré, sinon la raison du refus. */
    public static Component start(MinecraftServer server, int index) {
        LinkBook book = LinkState.of(server).book();
        if (!book.started()) return Component.translatable("soullink.not_started");
        if (battleId != null) return Component.translatable("soullink.arena_busy");
        if (index < 0 || index >= Gyms.count()) return Component.translatable("soullink.arena_unknown", Gyms.count());
        ServerPlayer first = server.getPlayerList().getPlayer(book.player(0));
        ServerPlayer second = server.getPlayerList().getPlayer(book.player(1));
        if (first == null || second == null) return Component.translatable("soullink.need_both");
        List<ServerPlayer> players = List.of(first, second);
        for (ServerPlayer p : players) {
            if (BattleRegistry.getBattleByParticipatingPlayer(p) != null) return Component.translatable("soullink.in_battle", p.getDisplayName());
            if (SoulLinkConfig.get().healBeforeArena) Cobblemon.INSTANCE.getStorage().getParty(p).heal();
            if (!canFight(p)) return Component.translatable("soullink.no_team", p.getDisplayName());
        }

        Gyms.Gym data = Gyms.get(index);
        Vec3 forward = Vec3.directionFromRotation(0, first.getYRot());
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        BattleActor[] us = new BattleActor[2];
        ChampionActor[] actors = new ChampionActor[2];
        for (int i = 0; i < 2; i++) {
            ServerPlayer p = players.get(i);
            us[i] = new PlayerBattleActor(p.getUUID(), Cobblemon.INSTANCE.getStorage().getParty(p).toBattleTeam(false, false, null));
            // Le camp d'en face est vu en miroir : chaque champion se place derrière son propre Pokémon.
            NPCEntity npc = spawn(first, data.champions().get(i), first.position().add(forward.scale(DISTANCE)).add(side.scale((1 - i) * 3)));
            champions.add(npc);
            List<BattlePokemon> team = npc.getParty().toBattleTeam(true, true, null);
            int skill = SoulLinkConfig.get().championSkill;
            actors[i] = new ChampionActor(npc, team, skill);
        }
        BattleStartResult result = BattleRegistry.startBattle(BattleFormat.Companion.getGEN_9_MULTI(),
                new BattleSide(us), new BattleSide(actors), false);
        if (!(result instanceof SuccessfulBattleStart ok)) {
            reset();
            return Component.translatable("soullink.arena_error");
        }
        battleId = ok.getBattle().getBattleId();
        gym = index;
        broadcast(server, Component.translatable("soullink.arena_start", index + 1,
                data.champions().get(0).name(), data.champions().get(1).name()).withStyle(ChatFormatting.GOLD));
        return null;
    }

    private static boolean canFight(ServerPlayer p) {
        for (Pokemon pokemon : Cobblemon.INSTANCE.getStorage().getParty(p)) if (!pokemon.isFainted()) return true;
        return false;
    }

    /** Hauteur du sol près de ce point, pour ne pas enterrer un champion ni le laisser flotter sur un terrain en pente. */
    private static double groundY(ServerLevel level, Vec3 at) {
        BlockPos base = BlockPos.containing(at);
        // Du plus proche au plus loin : dans un bâtiment, le sol doit passer avant le toit.
        for (int distance = 0; distance <= GROUND_SEARCH; distance++) {
            if (canStand(level, base.above(distance))) return base.getY() + distance;
            if (canStand(level, base.below(distance))) return base.getY() - distance;
        }
        return at.y;
    }

    private static boolean canStand(ServerLevel level, BlockPos feet) {
        return isFree(level, feet) && isFree(level, feet.above()) && !isFree(level, feet.below());
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static NPCEntity spawn(ServerPlayer near, Gyms.Champion champion, Vec3 at) {
        NPCEntity npc = CobblemonEntities.NPC.create(near.serverLevel());
        npc.setNpc(NPCClasses.getByIdentifier(NPC_CLASS));
        npc.moveTo(at.x, groundY(near.serverLevel(), at), at.z, near.getYRot() + 180, 0);
        // Sans cela, le corps et la tête gardent l'angle 0 et le champion peut tourner le dos aux joueurs.
        npc.setYBodyRot(npc.getYRot());
        npc.setYHeadRot(npc.getYRot());
        if (champion.skin() != null) npc.setForcedResourceIdentifier(ResourceLocation.parse(champion.skin()));
        npc.setCustomName(Component.literal(champion.name()));
        npc.setCustomNameVisible(true);
        npc.setPersistenceRequired();
        npc.setInvulnerable(true);
        npc.setMovable(false);
        NPCPartyStore party = new NPCPartyStore(npc);
        for (Pokemon pokemon : champion.createTeam()) party.add(pokemon);
        npc.setParty(party);
        near.serverLevel().addFreshEntity(npc);
        return npc;
    }

    /** Fait répondre les champions. Combat fini sans vainqueur (déconnexion, arrêt) : l'arène se libère, les K.O. déjà subis restent définitifs. */
    public static void tick(MinecraftServer server) {
        if (battleId == null) return;
        PokemonBattle battle = BattleRegistry.getBattle(battleId);
        if (battle != null) {
            for (BattleActor actor : battle.getActors()) if (actor instanceof ChampionActor champion) champion.answer();
            return;
        }
        reset();
        broadcast(server, Component.translatable("soullink.arena_interrupted").withStyle(ChatFormatting.YELLOW));
    }

    private static void onVictory(BattleVictoryEvent event) {
        if (battleId == null || !battleId.equals(event.getBattle().getBattleId())) return;
        MinecraftServer server = Cobblemon.INSTANCE.getImplementation().server();
        boolean won = event.getWinners().stream().anyMatch(a -> a instanceof PlayerBattleActor);
        int index = gym;
        reset();
        if (server == null) return;
        if (!won) {
            broadcast(server, Component.translatable("soullink.arena_lost").withStyle(ChatFormatting.DARK_RED));
            return;
        }
        LinkState state = LinkState.of(server);
        if (index == state.book().badges()) {
            state.book().setBadges(index + 1);
            state.setDirty();
        }
        broadcast(server, Component.translatable("soullink.arena_won", index + 1, state.book().badges(), Gyms.count()).withStyle(ChatFormatting.GREEN));
    }

    public static void reset() {
        battleId = null;
        gym = -1;
        for (NPCEntity npc : champions) npc.discard();
        champions.clear();
    }

    private static void broadcast(MinecraftServer server, Component text) {
        server.getPlayerList().broadcastSystemMessage(text, false);
    }
}
