package io.github.yanney.cobblemonsoullink.gametest;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.AIBattleActor;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleTypes;
import com.cobblemon.mod.common.battles.DefaultActionResponse;
import com.cobblemon.mod.common.battles.PassActionResponse;
import com.cobblemon.mod.common.battles.ShowdownActionRequest;
import com.cobblemon.mod.common.battles.ShowdownActionResponse;
import com.cobblemon.mod.common.battles.ai.RandomBattleAI;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.mojang.authlib.GameProfile;
import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import io.github.yanney.cobblemonsoullink.arena.ArenaBattle;
import io.github.yanney.cobblemonsoullink.arena.FinalDuel;
import io.github.yanney.cobblemonsoullink.arena.Gyms;
import io.github.yanney.cobblemonsoullink.arena.Matches;
import io.github.yanney.cobblemonsoullink.arena.Stadium;
import io.github.yanney.cobblemonsoullink.link.Adventure;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkEvents;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Tests en jeu avec deux joueurs simulés, sur un vrai serveur et de vrais combats Cobblemon. */
public class SoulLinkGameTest implements FabricGameTest {
    /** Très large : les tests tournent aussi vite que possible, et Showdown répond dans son propre fil. */
    private static final int BATTLE_TICKS = 5_000_000;
    /** Un combat sans aucune nouvelle pendant ce temps réel est bloqué (compter en ticks dépendrait de la machine). */
    private static final long STALL_NANOS = 120_000_000_000L;
    private static final int TEST_DISTANCE = 5;
    private static final String[] TEAM_A = {"charizard", "blastoise", "venusaur", "pidgeot", "gyarados", "machamp"};
    private static final String[] TEAM_B = {"gengar", "alakazam", "arcanine", "snorlax", "lapras", "nidoking"};

    /** Les seize équipes n'utilisent que des Pokémon qui existent vraiment dans Cobblemon. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "equipes")
    public void gymTeamsAreValid(GameTestHelper helper) {
        helper.assertTrue(Gyms.count() == 8, "8 arènes attendues, trouvé " + Gyms.count());
        for (int i = 0; i < Gyms.count(); i++) for (Gyms.Champion c : Gyms.get(i).champions()) for (String line : c.team()) {
            var species = PokemonSpecies.getByName(line.split(" ")[0]);
            helper.assertTrue(species != null && species.getImplemented(), c.name() + " : espèce absente de Cobblemon : " + line);
            Pokemon p = PokemonProperties.Companion.parse(line).create();
            helper.assertTrue(p.getSpecies() == species && p.getLevel() <= Gyms.get(i).levelCap(), c.name() + " : mauvais Pokémon : " + line);
        }
        helper.succeed();
    }

    /** Hors combat : la mort emporte l'âme sœur, même après une évolution et un échange. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "lien", timeoutTicks = 200)
    public void linkSurvivesEvolutionAndTrade(GameTestHelper helper) {
        ServerPlayer a = join(helper, "Alice", 0), b = join(helper, "Bob", 1);
        begin(a, b);
        Pokemon mine = give(a, "charmander", 20), theirs = give(b, "gastly", 20);
        Pokemon spareA = give(a, "pidgey", 20), spareB = give(b, "rattata", 20);
        link(a, b);
        mine.setSpecies(PokemonSpecies.getByName("charmeleon"));
        // Échange : chacun reçoit le Pokémon de l'autre.
        party(a).remove(mine);
        party(b).remove(theirs);
        party(a).add(theirs);
        party(b).add(mine);
        mine.setCurrentHealth(0);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(party(b).get(mine.getUuid()) == null, "le Pokémon K.O. doit être perdu");
            helper.assertTrue(party(a).get(theirs.getUuid()) == null, "son âme sœur doit être perdue");
            helper.assertTrue(party(a).get(spareA.getUuid()) != null && party(b).get(spareB.getUuid()) != null, "les autres paires doivent survivre");
            leave(a, b);
            helper.succeed();
        });
    }

    /** Deux joueurs bien plus forts : l'arène entière est jouée et le badge gagné. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "arene_gagnee", timeoutTicks = BATTLE_TICKS)
    public void strongTeamsWinTheFirstGym(GameTestHelper helper) {
        playArena(helper, 0, 60, true);
    }

    /** Deux joueurs trop faibles contre les équipes complètes de la 8e arène : défaite et paires perdues. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "arene_perdue", timeoutTicks = BATTLE_TICKS)
    public void weakTeamsLoseTheLastGym(GameTestHelper helper) {
        playArena(helper, 7, 10, false);
    }

    private void playArena(GameTestHelper helper, int gym, int level, boolean expectWin) {
        ServerPlayer a = join(helper, "Alice", 0), b = join(helper, "Bob", 1);
        MinecraftServer server = helper.getLevel().getServer();
        begin(a, b);
        for (String s : TEAM_A) give(a, s, level);
        for (String s : TEAM_B) give(b, s, level);
        link(a, b);
        LinkBook book = LinkState.of(server).book();
        book.setBadges(gym);
        Component refusal = ArenaBattle.start(server, gym);
        helper.assertTrue(refusal == null, "refus : " + (refusal == null ? "" : refusal.getString()));
        PokemonBattle battle = BattleRegistry.getBattle(ArenaBattle.battleId());
        int actors = 0;
        for (BattleActor ignored : battle.getActors()) actors++;
        helper.assertTrue(actors == 4, "4 combattants attendus, trouvé " + actors);
        helper.assertTrue(battle.getFormat().getBattleType() == BattleTypes.INSTANCE.getMULTI(), "le combat doit rester à quatre");
        if (FabricLoader.getInstance().isModLoaded("cobblemonduo")) {
            for (BattleActor actor : battle.getActors()) if (actor instanceof AIBattleActor champion) {
                String ai = champion.getBattleAI().getClass().getSimpleName();
                helper.assertTrue(!ai.equals("StrongBattleAI"), "Cobblemon Duo est là, mais le champion a gardé l'IA de Cobblemon");
                CobblemonSoulLink.LOGGER.info("IA de {} : {}", actor.getName().getString(), ai);
            }
        }
        helper.assertTrue(BattleRegistry.getBattleByParticipatingPlayer(a) == battle
                && BattleRegistry.getBattleByParticipatingPlayer(b) == battle, "les deux joueurs doivent être dans le même combat");
        boolean[] sawCondemned = {false};
        long[] endedAt = {-1};
        StallWatch watch = new StallWatch(battle);
        helper.onEachTick(() -> {
            if (endedAt[0] < 0) {
                for (ServerPlayer p : new ServerPlayer[]{a, b}) {
                    p.serverLevel().getChunkSource().move(p);
                    playRandomly(p);
                }
                if (ArenaBattle.battleId() != null) {
                    watch.check(helper);
                    // Pendant le combat, un condamné reste dans l'équipe : il finit le combat.
                    for (UUID id : book.condemned()) {
                        sawCondemned[0] = true;
                        helper.assertTrue(party(a).get(id) != null || party(b).get(id) != null, "condamné retiré en plein combat");
                    }
                    return;
                }
                endedAt[0] = helper.getTick();
                return;
            }
            if (helper.getTick() < endedAt[0] + 40) return;
            int dead = 0;
            for (LinkBook.Pair pair : book.pairs()) {
                for (int slot = 0; slot < 2; slot++) {
                    boolean present = party(slot == 0 ? a : b).get(pair.pokemon(slot)) != null;
                    helper.assertTrue(present != pair.dead(), "paire " + pair.name(0) + "/" + pair.name(1) + " : mort=" + pair.dead() + " présent=" + present);
                }
                if (pair.dead()) dead++;
            }
            helper.assertTrue(book.condemned().isEmpty(), "il reste des condamnés");
            helper.assertTrue(book.badges() == (expectWin ? gym + 1 : gym), "badges : " + book.badges());
            if (!expectWin) helper.assertTrue(sawCondemned[0] && dead == 6, "toutes les paires doivent être perdues, trouvé " + dead);
            leave(a, b);
            helper.succeed();
        });
    }

    /** Le duel final se joue en duo, au niveau 50, et personne n'y meurt pour de vrai. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "duel", timeoutTicks = BATTLE_TICKS)
    public void finalDuelKillsNobody(GameTestHelper helper) {
        ServerPlayer a = join(helper, "Alice", 0), b = join(helper, "Bob", 1);
        MinecraftServer server = helper.getLevel().getServer();
        begin(a, b);
        for (int i = 0; i < 3; i++) {
            give(a, TEAM_A[i], 62);
            give(b, TEAM_B[i], 30);
        }
        link(a, b);
        LinkBook book = LinkState.of(server).book();
        helper.assertTrue(FinalDuel.start(server) != null, "le duel doit attendre la dernière arène");
        book.setBadges(Gyms.count());
        helper.assertTrue(FinalDuel.start(server) == null, "le duel doit démarrer");
        PokemonBattle battle = BattleRegistry.getBattle(FinalDuel.battleId());
        for (BattleActor actor : battle.getActors()) {
            helper.assertTrue(actor.getActivePokemon().size() == 2, "deux Pokémon actifs par joueur attendus");
            actor.getPokemonList().forEach(p -> helper.assertTrue(p.getEffectedPokemon().getLevel() == 50, "tous doivent être au niveau 50"));
        }
        StallWatch watch = new StallWatch(battle);
        helper.onEachTick(() -> {
            if (FinalDuel.battleId() != null) {
                watch.check(helper);
                for (ServerPlayer p : new ServerPlayer[]{a, b}) {
                    p.serverLevel().getChunkSource().move(p);
                    playRandomly(p);
                }
                return;
            }
            helper.assertTrue(book.pairs().stream().noneMatch(LinkBook.Pair::dead), "le duel ne doit tuer personne");
            for (int i = 0; i < 3; i++) helper.assertTrue(party(a).get(i).getLevel() == 62 && party(b).get(i).getLevel() == 30, "les vrais niveaux doivent rester");
            leave(a, b);
            helper.succeed();
        });
    }

    /** Une déconnexion arrête le combat sans tuer personne, et l'arène peut être relancée. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "deconnexion", timeoutTicks = 400)
    public void disconnectStopsTheArenaWithoutDeaths(GameTestHelper helper) {
        ServerPlayer a = join(helper, "Alice", 0), b = join(helper, "Bob", 1);
        MinecraftServer server = helper.getLevel().getServer();
        begin(a, b);
        give(a, "charizard", 30);
        give(b, "gengar", 30);
        link(a, b);
        helper.assertTrue(ArenaBattle.start(server, 0) == null, "l'arène doit démarrer");
        helper.runAfterDelay(60, () -> {
            // Un joueur simulé n'a pas de vraie connexion : on déclenche nous-mêmes l'événement que Cobblemon écoute.
            ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(b.connection, server);
            server.getPlayerList().remove(b);
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(ArenaBattle.battleId() == null, "l'arène doit être libérée");
            helper.assertTrue(BattleRegistry.getBattleByParticipatingPlayer(a) == null, "Alice est restée bloquée en combat");
            helper.assertTrue(!LinkState.of(server).book().pairs().get(0).dead(), "personne ne doit mourir");
            server.getPlayerList().remove(a);
            helper.succeed();
        });
    }

    /** Au stade : les joueurs y sont emmenés pour l'arène puis pour le duel, et ramenés à leur place après chaque combat. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "stade", timeoutTicks = 3000)
    public void fightsTakePlaceInTheStadium(GameTestHelper helper) throws IOException {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("cobblemonsoullink/arenas/arena.nbt");
        Files.createDirectories(file.getParent());
        NbtIo.writeCompressed(flatStadium(), file);
        ServerPlayer a = join(helper, "Alice", 0), b = join(helper, "Bob", 1);
        MinecraftServer server = helper.getLevel().getServer();
        for (int i = 0; i < 2; i++) {
            give(a, TEAM_A[i], 30);
            give(b, TEAM_B[i], 30);
        }
        Vec3 home = a.position();
        Matches.reset();
        helper.assertTrue(Adventure.start(server, a, a) != null, "il faut deux joueurs différents");
        helper.assertTrue(Adventure.start(server, a, b) == null, "l'aventure doit commencer");
        LinkBook book = LinkState.of(server).book();
        helper.assertTrue(book.pairs().size() == 2 && book.pairs().stream().allMatch(LinkBook.Pair::complete), "les équipes de départ doivent être liées");
        helper.assertTrue(Matches.duel(server) != null, "le duel doit attendre la dernière arène");
        helper.assertTrue(Matches.next(server) == null, "l'arène 1 doit être prévue");
        helper.assertTrue(Matches.next(server) != null, "un seul combat à la fois");
        int[] step = {0};
        helper.onEachTick(() -> {
            for (ServerPlayer p : new ServerPlayer[]{a, b}) p.serverLevel().getChunkSource().move(p);
            boolean arena = step[0] == 0;
            UUID id = arena ? ArenaBattle.battleId() : FinalDuel.battleId();
            if (step[0] % 2 == 0) {
                if (id == null) return;
                double gap = a.distanceTo(b);
                helper.assertTrue(inStadium(a) && inStadium(b), "les joueurs doivent être au stade");
                helper.assertTrue(a.serverLevel().getBlockState(a.blockPosition().below()).is(Blocks.STONE), "Alice doit être posée sur le terrain");
                helper.assertTrue(Math.abs(gap - (arena ? 3 : 8)) < 0.1, "écart entre les joueurs : " + gap);
                BattleRegistry.getBattle(id).stop();
                step[0]++;
                return;
            }
            if (inStadium(a) || inStadium(b)) return;
            helper.assertTrue(a.position().distanceTo(home) < 1, "Alice doit revenir à sa place");
            if (step[0] == 1) {
                book.setBadges(Gyms.count());
                helper.assertTrue(Matches.next(server) == null, "le duel doit être prévu");
                step[0]++;
                return;
            }
            LinkState.of(server).setStadium(null);
            try {
                Files.delete(file);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            leave(a, b);
            helper.succeed();
        });
    }

    private static boolean inStadium(ServerPlayer p) {
        Vec3 center = LinkState.of(p.server).stadium();
        return p.level() == Stadium.level(p.server) && center != null && p.position().distanceTo(center) < 12;
    }

    /** Un sol de pierre de 21 blocs de côté, au format des structures de Minecraft. */
    private static CompoundTag flatStadium() {
        CompoundTag stone = new CompoundTag();
        stone.putString("Name", "minecraft:stone");
        ListTag palette = new ListTag(), blocks = new ListTag();
        palette.add(stone);
        for (int i = 0; i < 21 * 21; i++) {
            CompoundTag block = new CompoundTag();
            block.put("pos", ints(i % 21, 0, i / 21));
            block.putInt("state", 0);
            blocks.add(block);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("size", ints(21, 8, 21));
        tag.put("palette", palette);
        tag.put("blocks", blocks);
        return tag;
    }

    private static ListTag ints(int... values) {
        ListTag list = new ListTag();
        for (int v : values) list.add(IntTag.valueOf(v));
        return list;
    }

    /** Fait échouer le test, avec l'état du combat dans le journal, quand le combat n'avance plus. */
    private static final class StallWatch {
        private final PokemonBattle battle;
        private int lines = -1;
        private long since;

        StallWatch(PokemonBattle battle) {
            this.battle = battle;
        }

        void check(GameTestHelper helper) {
            int now = battle.getBattleLog().size();
            if (now != lines) {
                lines = now;
                since = System.nanoTime();
            } else if (System.nanoTime() - since > STALL_NANOS) {
                String state = "combat bloqué : " + describe(battle);
                CobblemonSoulLink.LOGGER.error(state);
                helper.fail(state);
            }
        }
    }

    /** État du combat, pour comprendre un blocage. */
    private static String describe(PokemonBattle battle) {
        StringBuilder out = new StringBuilder("tour " + battle.getTurn());
        for (BattleActor actor : battle.getActors()) {
            out.append("\n").append(actor.getName().getString()).append(" doit choisir=").append(actor.getMustChoose())
                    .append(" attend=").append(actor.getRequest() == null ? "?" : actor.getRequest().getWait())
                    .append(" réponses=").append(actor.getResponses());
            actor.getPokemonList().forEach(p -> out.append(" ").append(p.getName().getString()).append(":").append(p.getHealth()));
        }
        var log = battle.getBattleLog();
        out.append("\n").append(String.join("\n", log.subList(Math.max(0, log.size() - 6), log.size())));
        return out.toString();
    }

    private static void begin(ServerPlayer a, ServerPlayer b) {
        Matches.reset();
        LinkState.of(a.server).book().start(a.getUUID(), b.getUUID());
    }

    /** Lie les deux équipes place par place. */
    private static void link(ServerPlayer a, ServerPlayer b) {
        for (int i = 0; i < 6; i++) for (ServerPlayer p : new ServerPlayer[]{a, b}) {
            Pokemon pokemon = party(p).get(i);
            if (pokemon != null) LinkEvents.capture(p, pokemon, "cobblemonsoullink:place_" + (i + 1));
        }
    }

    private static com.cobblemon.mod.common.api.storage.party.PlayerPartyStore party(ServerPlayer p) {
        return Cobblemon.INSTANCE.getStorage().getParty(p);
    }

    private static Pokemon give(ServerPlayer p, String species, int level) {
        Pokemon pokemon = PokemonProperties.Companion.parse(species + " level=" + level).create();
        party(p).add(pokemon);
        return pokemon;
    }

    private static void leave(ServerPlayer... players) {
        for (ServerPlayer p : players) p.server.getPlayerList().remove(p);
    }

    /** Joue un coup au hasard dès que Cobblemon attend le choix de ce joueur. */
    private static void playRandomly(ServerPlayer player) {
        PokemonBattle battle = BattleRegistry.getBattleByParticipatingPlayer(player);
        if (battle == null || battle.getEnded()) return;
        BattleActor actor = battle.getActor(player);
        if (actor == null || !actor.getMustChoose()) return;
        ShowdownActionRequest request = actor.getRequest();
        if (request == null || request.getWait()) return;
        RandomBattleAI ai = new RandomBattleAI();
        // Cette IA marque les Pokémon qu'elle envoie, et Cobblemon n'efface ces marques que pour ses PNJ. Sans ça, un Pokémon
        // rappelé de force (Hurlement…) ne peut plus être renvoyé : l'IA passe son tour et le combat se bloque.
        actor.getPokemonList().forEach(p -> p.setWillBeSwitchedIn(false));
        actor.setActionResponses(request.iterate(actor.getActivePokemon(),
                (active, moves, force) -> {
                    // L'IA au hasard répond « default » pour une place vide, ce que Showdown refuse. L'interface d'un vrai joueur envoie « pass ».
                    ShowdownActionResponse answer = ai.choose(active, battle, actor.getSide(), moves, force);
                    return answer instanceof DefaultActionResponse ? PassActionResponse.INSTANCE : answer;
                }));
    }

    private static ServerPlayer join(GameTestHelper helper, String name, int index) {
        MinecraftServer server = helper.getLevel().getServer();
        // Le serveur de test démarre avec une distance nulle : seules les entités du chunk du joueur vivraient,
        // et un Pokémon envoyé dans le chunk voisin bloquerait le combat (impossible en vrai jeu).
        server.getPlayerList().setViewDistance(TEST_DISTANCE);
        server.getPlayerList().setSimulationDistance(TEST_DISTANCE);
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), profile, ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1 + index * 2, 1, 2)));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, 0f, 0f);
        player.setInvulnerable(true);
        return player;
    }
}
