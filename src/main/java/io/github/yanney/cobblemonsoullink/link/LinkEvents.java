package io.github.yanney.cobblemonsoullink.link;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent;
import com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonFaintedEvent;
import com.cobblemon.mod.common.api.events.starter.StarterChosenEvent;
import com.cobblemon.mod.common.api.storage.PokemonStore;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.properties.BattleCloneProperty;
import io.github.yanney.cobblemonsoullink.arena.Gyms;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.UUID;
import java.util.function.Consumer;

/** Relie le registre des paires au jeu : captures, K.O., perte définitive, niveau maximum. */
public final class LinkEvents {
    /** Fréquence de la vérification des Pokémon condamnés. */
    private static final int BURY_EVERY_TICKS = 10;

    private LinkEvents() {}

    public static void register() {
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(Priority.NORMAL, (Consumer<ThrownPokeballHitEvent>) LinkEvents::onBallHit);
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, (Consumer<PokemonCapturedEvent>) event ->
                capture(event.getPlayer(), event.getPokemon(), zone(event.getPlayer().serverLevel(), event.getPokeBallEntity().blockPosition())));
        CobblemonEvents.STARTER_CHOSEN.subscribe(Priority.LOWEST, (Consumer<StarterChosenEvent>) event ->
                capture(event.getPlayer(), event.getPokemon(), Adventure.STARTER_ZONE));
        CobblemonEvents.POKEMON_FAINTED.subscribe(Priority.NORMAL, (Consumer<PokemonFaintedEvent>) LinkEvents::onFainted);
        CobblemonEvents.EXPERIENCE_GAINED_EVENT_PRE.subscribe(Priority.LOWEST, (Consumer<ExperienceGainedEvent.Pre>) LinkEvents::onExperience);
    }

    /** Zone de capture = biome (chaque biome du Nether et de l'End compte aussi). */
    public static String zone(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().map(key -> key.location().toString()).orElse("minecraft:plains");
    }

    public static Component zoneName(String zone) {
        return Component.translatable(ResourceLocation.parse(zone).toLanguageKey("biome"));
    }

    /** Surnom, ou clé de traduction de l'espèce : chaque joueur lit le nom dans la langue de son jeu. */
    private static String nameKey(Pokemon pokemon) {
        Component name = pokemon.getDisplayName(false);
        return name.getContents() instanceof TranslatableContents t ? t.getKey() : name.getString();
    }

    /** Nom affichable d'un membre de la paire. */
    public static Component name(LinkBook.Pair pair, int slot) {
        String name = pair.name(slot);
        return name.isEmpty() ? Component.literal("?") : Component.translatableWithFallback(name, name);
    }

    /** Un Pokémon a pu évoluer ou changer de surnom depuis sa capture. */
    private static void refreshNames(MinecraftServer server, LinkBook book, LinkBook.Pair pair) {
        for (int member = 0; member < 2; member++) {
            UUID id = pair.pokemon(member);
            if (id == null) continue;
            for (int slot = 0; slot < 2; slot++) {
                ServerPlayer p = server.getPlayerList().getPlayer(book.player(slot));
                Pokemon pokemon = p == null ? null : find(p, id);
                if (pokemon != null) book.rename(id, nameKey(pokemon));
            }
        }
    }

    private static Pokemon find(ServerPlayer player, UUID id) {
        Pokemon inParty = Cobblemon.INSTANCE.getStorage().getParty(player).get(id);
        return inParty != null ? inParty : Cobblemon.INSTANCE.getStorage().getPC(player).get(id);
    }

    private static void onBallHit(ThrownPokeballHitEvent event) {
        if (!SoulLinkConfig.get().oneCatchPerBiome) return;
        if (!(event.getPokeBall().getOwner() instanceof ServerPlayer player)) return;
        LinkBook book = LinkState.of(player.server).book();
        int slot = book.started() ? book.slotOf(player.getUUID()) : -1;
        String zone = zone(player.serverLevel(), event.getPokeBall().blockPosition());
        if (slot < 0 || !book.zoneUsed(slot, zone)) return;
        event.cancel();
        player.displayClientMessage(Component.translatable("soullink.zone_used", zoneName(zone)).withStyle(ChatFormatting.RED), true);
    }

    /** Inscrit une capture et l'annonce. */
    public static void capture(ServerPlayer player, Pokemon pokemon, String zone) {
        LinkState state = LinkState.of(player.server);
        LinkBook book = state.book();
        int slot = book.started() ? book.slotOf(player.getUUID()) : -1;
        if (slot < 0 || book.pairOf(pokemon.getUuid()) != null) return;
        LinkBook.Pair pair = book.capture(slot, pokemon.getUuid(), nameKey(pokemon), zone);
        state.setDirty();
        if (pair.dead()) return;
        broadcast(player.server, pair.complete()
                ? Component.translatable("soullink.linked", name(pair, 0), name(pair, 1), zoneName(zone)).withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.translatable("soullink.waiting", name(pair, slot), zoneName(zone)).withStyle(ChatFormatting.GRAY));
    }

    private static void onFainted(PokemonFaintedEvent event) {
        // Entre joueurs, le combat se joue sur des copies : leur K.O. ne tue personne.
        if (BattleCloneProperty.INSTANCE.isBattleClone().matches(event.getPokemon())) return;
        MinecraftServer server = Cobblemon.INSTANCE.getImplementation().server();
        if (server == null) return;
        faint(server, event.getPokemon().getUuid());
    }

    /** Un Pokémon suivi tombe K.O. : la paire est perdue. L'âme sœur en combat finit son combat, puis disparaît. */
    public static void faint(MinecraftServer server, UUID pokemon) {
        LinkState state = LinkState.of(server);
        LinkBook book = state.book();
        LinkBook.Pair pair = book.faint(pokemon);
        if (pair == null) return;
        refreshNames(server, book, pair);
        state.setDirty();
        int slot = pair.fallen();
        ServerPlayer culprit = server.getPlayerList().getPlayer(book.player(slot));
        Component who = culprit == null ? Component.literal("?") : culprit.getDisplayName();
        Component text = pair.complete()
                ? Component.translatable("soullink.death", name(pair, slot), who, name(pair, 1 - slot)).withStyle(ChatFormatting.DARK_RED)
                : Component.translatable("soullink.death_alone", name(pair, slot), who).withStyle(ChatFormatting.DARK_RED);
        broadcast(server, text);
        for (int i = 0; i < 2; i++) {
            ServerPlayer p = server.getPlayerList().getPlayer(book.player(i));
            if (p == null) continue;
            // Court : le titre doit avoir disparu quand le joueur ouvre le menu pour envoyer le Pokémon suivant.
            p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
            p.connection.send(new ClientboundSetSubtitleTextPacket(pair.complete()
                    ? Component.empty().append(name(pair, 0)).append(" † ").append(name(pair, 1))
                    : Component.empty().append(name(pair, slot)).append(" †")));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("soullink.death_title").withStyle(ChatFormatting.DARK_RED)));
            p.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.MASTER, 1f, 0.6f);
            p.playNotifySound(SoundEvents.WITHER_DEATH, SoundSource.MASTER, 0.4f, 1.4f);
        }
    }

    /** Retire les Pokémon condamnés dès que leur détenteur est connecté et hors combat. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % BURY_EVERY_TICKS != 0) return;
        LinkState state = LinkState.of(server);
        LinkBook book = state.book();
        for (UUID id : book.condemned()) {
            // On cherche chez les deux joueurs : le Pokémon a pu être échangé depuis sa capture.
            for (int slot = 0; slot < 2; slot++) {
                ServerPlayer p = server.getPlayerList().getPlayer(book.player(slot));
                if (p == null || BattleRegistry.getBattleByParticipatingPlayer(p) != null) continue;
                if (removeFrom(Cobblemon.INSTANCE.getStorage().getParty(p), id)
                        || removeFrom(Cobblemon.INSTANCE.getStorage().getPC(p), id)) {
                    book.buried(id);
                    state.setDirty();
                    break;
                }
            }
        }
    }

    private static boolean removeFrom(PokemonStore<?> store, UUID id) {
        Pokemon pokemon = store.get(id);
        if (pokemon == null) return false;
        pokemon.recall();
        return store.remove(pokemon);
    }

    private static void onExperience(ExperienceGainedEvent.Pre event) {
        ServerPlayer owner = event.getPokemon().getOwnerPlayer();
        if (owner == null || !SoulLinkConfig.get().levelCap) return;
        LinkBook book = LinkState.of(owner.server).book();
        if (!book.started() || book.slotOf(owner.getUUID()) < 0 || book.badges() >= Gyms.count()) return;
        int room = event.getPokemon().getExperienceToLevel(Gyms.get(book.badges()).levelCap());
        event.setExperience(Math.max(0, Math.min(event.getExperience(), room)));
    }

    static void broadcast(MinecraftServer server, Component text) {
        server.getPlayerList().broadcastSystemMessage(text, false);
    }
}
