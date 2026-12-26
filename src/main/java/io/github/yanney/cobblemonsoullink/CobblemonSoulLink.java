package io.github.yanney.cobblemonsoullink;

import io.github.yanney.cobblemonsoullink.arena.ArenaBattle;
import io.github.yanney.cobblemonsoullink.arena.FinalDuel;
import io.github.yanney.cobblemonsoullink.arena.Gyms;
import io.github.yanney.cobblemonsoullink.arena.Matches;
import io.github.yanney.cobblemonsoullink.arena.Stadium;
import io.github.yanney.cobblemonsoullink.command.SoulLinkCommands;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import io.github.yanney.cobblemonsoullink.link.LinkEvents;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import io.github.yanney.cobblemonsoullink.net.HudPayload;
import io.github.yanney.cobblemonsoullink.net.ScenePayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cobblemon Soul Link : les Pokémon des deux joueurs sont liés par paires (même biome de capture).
 * Un K.O. fait perdre les deux pour toujours. Les arènes se jouent à deux contre deux champions.
 */
public class CobblemonSoulLink implements ModInitializer {
    public static final String MOD_ID = "cobblemonsoullink";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        SoulLinkConfig.load();
        Gyms.load();
        LinkEvents.register();
        ArenaBattle.register();
        FinalDuel.register();
        HudPayload.register();
        GameSetup.register();
        PayloadTypeRegistry.playS2C().register(ScenePayload.TYPE, ScenePayload.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> SoulLinkCommands.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            LinkEvents.tick(server);
            Stadium.tick(server);
            ArenaBattle.tick(server);
            FinalDuel.tick(server);
            Matches.tick(server);
            HudPayload.tick(server);
        });
        // Aventure reprise : si le stade n'avait pas fini d'être collé, on recommence tout de suite.
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (LinkState.of(server).book().started()) Stadium.prepare(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Matches.reset();
            Stadium.stop();
            HudPayload.reset();
        });
        PlayerSaves.register();
        LOGGER.info("Cobblemon Soul Link chargé");
    }
}
