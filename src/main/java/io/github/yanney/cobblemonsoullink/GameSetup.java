package io.github.yanney.cobblemonsoullink;

import io.github.yanney.cobblemonsoullink.arena.Gyms;
import io.github.yanney.cobblemonsoullink.arena.Matches;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import io.github.yanney.cobblemonsoullink.link.Adventure;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import io.github.yanney.cobblemonsoullink.net.MenuPayload;
import io.github.yanney.cobblemonsoullink.net.OpenSetupPayload;
import io.github.yanney.cobblemonsoullink.net.SetupOption;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;

/** Menu de l'aventure : chaque réglage est lu dans la config et sait s'y écrire. */
public final class GameSetup {
    /** Un réglage et la façon de l'enregistrer. */
    private record Entry(SetupOption option, IntConsumer apply) {}

    /** Joueurs proposés à la dernière ouverture : les réglages « joueur » sont des places dans cette liste. */
    private static List<UUID> offered = List.of();
    private static final int[] chosen = {0, 1};

    private GameSetup() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(OpenSetupPayload.TYPE, OpenSetupPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MenuPayload.TYPE, MenuPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MenuPayload.TYPE, (payload, context) -> receive(context.player(), payload));
    }

    private static Entry player(String key, int slot) {
        return new Entry(new SetupOption(key, "game", "minecraft:player_head", SetupOption.PLAYER, chosen[slot], 0,
                Math.max(1, offered.size() - 1), 1), v -> chosen[slot] = v);
    }

    private static Entry on(String key, String category, String icon, boolean value, java.util.function.Consumer<Boolean> apply) {
        return new Entry(new SetupOption(key, category, icon, SetupOption.BOOL, value ? 1 : 0, 0, 1, 1), v -> apply.accept(v != 0));
    }

    private static Entry number(String key, String category, String icon, int value, int min, int max, int step, IntConsumer apply) {
        return new Entry(new SetupOption(key, category, icon, SetupOption.NUMBER, value, min, max, step), apply);
    }

    private static List<Entry> entries() {
        SoulLinkConfig c = SoulLinkConfig.get();
        return List.of(
                player("player1", 0),
                player("player2", 1),
                on("one_catch", "game", "cobblemon:poke_ball", c.oneCatchPerBiome, v -> c.oneCatchPerBiome = v),
                on("level_cap", "game", "minecraft:experience_bottle", c.levelCap, v -> c.levelCap = v),
                on("stadium", "arenas", "minecraft:bricks", c.useStadium, v -> c.useStadium = v),
                on("heal", "arenas", "cobblemon:potion", c.healBeforeArena, v -> c.healBeforeArena = v),
                number("skill", "arenas", "minecraft:enchanted_book", c.championSkill, 0, 5, 1, v -> c.championSkill = v),
                number("duel_level", "arenas", "minecraft:diamond_sword", c.duelLevel, 5, 100, 5, v -> c.duelLevel = v));
    }

    /** Ouvre le menu ; renvoie false si ce client n'a pas le mod. */
    public static boolean open(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, OpenSetupPayload.TYPE)) return false;
        MinecraftServer server = player.server;
        LinkBook book = LinkState.of(server).book();
        List<ServerPlayer> online = server.getPlayerList().getPlayers().stream().filter(p -> !p.isSpectator()).toList();
        offered = online.stream().map(ServerPlayer::getUUID).toList();
        // Les partenaires de l'aventure en cours, sinon celui qui ouvre le menu et le premier autre joueur.
        int first = book.started() ? offered.indexOf(book.player(0)) : -1;
        chosen[0] = first >= 0 ? first : Math.max(0, offered.indexOf(player.getUUID()));
        int second = book.started() ? offered.indexOf(book.player(1)) : -1;
        chosen[1] = second >= 0 && second != chosen[0] ? second : chosen[0] == 0 ? 1 : 0;
        ServerPlayNetworking.send(player, new OpenSetupPayload(entries().stream().map(Entry::option).toList(),
                online.stream().map(p -> p.getGameProfile().getName()).toList(), book.started(), book.badges(), Gyms.count()));
        return true;
    }

    /** Réception du menu, réservée aux opérateurs : enregistre les réglages puis lance ce qui est demandé. */
    private static void receive(ServerPlayer player, MenuPayload payload) {
        if (!player.hasPermissions(2)) return;
        int sent = Math.min(payload.keys().size(), payload.values().size());
        for (Entry e : entries()) {
            int i = payload.keys().indexOf(e.option().key());
            // withValue borne la valeur reçue.
            if (i >= 0 && i < sent) e.apply().accept(e.option().withValue(payload.values().get(i)).value());
        }
        SoulLinkConfig.save();
        MinecraftServer server = player.server;
        Component refusal = switch (payload.action()) {
            case MenuPayload.START -> Adventure.start(server, offered(server, 0), offered(server, 1));
            case MenuPayload.NEXT_FIGHT -> Matches.next(server);
            default -> null;
        };
        if (refusal != null) player.sendSystemMessage(refusal.copy().withStyle(ChatFormatting.RED));
    }

    private static ServerPlayer offered(MinecraftServer server, int slot) {
        return chosen[slot] < offered.size() ? server.getPlayerList().getPlayer(offered.get(chosen[slot])) : null;
    }
}
