package io.github.yanney.cobblemonsoullink.link;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.pokeball.ThrownPokeballHitEvent;
import com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent;
import com.cobblemon.mod.common.api.events.pokemon.PokemonFaintedEvent;
import com.cobblemon.mod.common.api.storage.PokemonStore;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.properties.BattleCloneProperty;
import io.github.yanney.cobblemonsoullink.arena.Gyms;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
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
        LinkBook.Pair pair = book.capture(slot, pokemon.getUuid(), pokemon.getDisplayName(false).getString(), zone);
        state.setDirty();
        if (pair.dead()) return;
        broadcast(player.server, pair.complete()
                ? Component.translatable("soullink.linked", pair.name(0), pair.name(1), zoneName(zone)).withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.translatable("soullink.waiting", pair.name(slot), zoneName(zone)).withStyle(ChatFormatting.GRAY));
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
        state.setDirty();
        int slot = pair.fallen();
        ServerPlayer culprit = server.getPlayerList().getPlayer(book.player(slot));
        Component who = culprit == null ? Component.literal("?") : culprit.getDisplayName();
        Component text = pair.complete()
                ? Component.translatable("soullink.death", pair.name(slot), who, pair.name(1 - slot)).withStyle(ChatFormatting.DARK_RED)
                : Component.translatable("soullink.death_alone", pair.name(slot), who).withStyle(ChatFormatting.DARK_RED);
        broadcast(server, text);
        for (int i = 0; i < 2; i++) {
            ServerPlayer p = server.getPlayerList().getPlayer(book.player(i));
            if (p == null) continue;
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(pair.complete()
                    ? pair.name(0) + " † " + pair.name(1) : pair.name(slot) + " †")));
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
