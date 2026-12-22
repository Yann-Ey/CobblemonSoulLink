package io.github.yanney.cobblemonsoullink.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Réglages du mod, lus depuis config/cobblemonsoullink.json (créé au premier lancement). */
public class SoulLinkConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static SoulLinkConfig instance = new SoulLinkConfig();

    /** Une seule capture par joueur et par biome. */
    public boolean oneCatchPerBiome = true;
    /** L'expérience s'arrête au niveau maximum de la prochaine arène. */
    public boolean levelCap = true;
    /** Niveau de jeu des champions (0 à 5, échelle de Cobblemon). */
    public int championSkill = 5;
    /** Niveau de tous les Pokémon pendant le duel final. */
    public int duelLevel = 50;
    /** Soigne les deux équipes avant chaque arène. */
    public boolean healBeforeArena = true;
    /** Les arènes et le duel final ont lieu au stade, si son fichier est présent. */
    public boolean useStadium = true;
    /** Nom du fichier du stade, sans « .nbt », dans config/cobblemonsoullink/arenas ou config/cobblemongamble/arenas. */
    public String stadiumFile = "arena";

    public static SoulLinkConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("cobblemonsoullink.json");
    }

    public static void load() {
        try {
            if (Files.exists(path())) {
                try (Reader reader = Files.newBufferedReader(path())) {
                    SoulLinkConfig read = GSON.fromJson(reader, SoulLinkConfig.class);
                    if (read != null) instance = read;
                }
            }
        } catch (Exception e) {
            CobblemonSoulLink.LOGGER.error("Config illisible, réglages par défaut utilisés", e);
            return;
        }
        save();
    }

    public static void save() {
        try (Writer writer = Files.newBufferedWriter(path())) {
            GSON.toJson(instance, writer);
        } catch (Exception e) {
            CobblemonSoulLink.LOGGER.error("Impossible d'enregistrer la config", e);
        }
    }
}
