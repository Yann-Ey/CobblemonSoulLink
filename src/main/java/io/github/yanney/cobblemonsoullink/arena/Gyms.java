package io.github.yanney.cobblemonsoullink.arena;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.google.gson.Gson;
import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Les arènes et leurs équipes, lues dans gyms.json (dans le mod).
 * Un fichier config/cobblemonsoullink/gyms.json les remplace entièrement s'il existe.
 */
public final class Gyms {
    /**
     * Un champion : son nom, son apparence (facultative, fiche de bedrock/npcs/variations) et ses Pokémon,
     * au format de Cobblemon (« onix level=14 held_item=… »).
     */
    public record Champion(String name, String skin, List<String> team) {
        public List<Pokemon> createTeam() {
            List<Pokemon> out = new ArrayList<>();
            for (String line : team) out.add(PokemonProperties.Companion.parse(line).create());
            return out;
        }
    }

    public record Gym(String type, int levelCap, List<Champion> champions) {}

    private static List<Gym> gyms = List.of();

    private Gyms() {}

    public static List<String> types() { return gyms.stream().map(Gym::type).toList(); }
    public static int count() { return gyms.size(); }
    public static Gym get(int index) { return gyms.get(index); }

    public static void load() {
        Path custom = FabricLoader.getInstance().getConfigDir().resolve("cobblemonsoullink").resolve("gyms.json");
        try (Reader reader = Files.exists(custom) ? Files.newBufferedReader(custom)
                : new InputStreamReader(Gyms.class.getResourceAsStream("/data/cobblemonsoullink/gyms.json"), StandardCharsets.UTF_8)) {
            List<Gym> read = List.of(new Gson().fromJson(reader, Gym[].class));
            for (Gym gym : read) if (gym.champions().size() != 2) throw new IllegalStateException("Il faut 2 champions par arène : " + gym.type());
            gyms = read;
        } catch (Exception e) {
            CobblemonSoulLink.LOGGER.error("Équipes des arènes illisibles", e);
        }
    }
}
