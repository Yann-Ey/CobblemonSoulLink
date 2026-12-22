package io.github.yanney.cobblemonsoullink.command;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.yanney.cobblemonsoullink.GameSetup;
import io.github.yanney.cobblemonsoullink.arena.Matches;
import io.github.yanney.cobblemonsoullink.arena.Stadium;
import io.github.yanney.cobblemonsoullink.link.Adventure;
import io.github.yanney.cobblemonsoullink.link.LinkBook;
import io.github.yanney.cobblemonsoullink.link.LinkEvents;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /soullink (menu) | start | paires | arene | duel | stade | debug … */
public final class SoulLinkCommands {
    private SoulLinkCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("soullink").executes(SoulLinkCommands::menu)
                .then(literal("paires").executes(SoulLinkCommands::pairs))
                .then(literal("start").requires(s -> s.hasPermission(2))
                        .then(argument("joueur1", EntityArgument.player())
                                .then(argument("joueur2", EntityArgument.player()).executes(SoulLinkCommands::start))))
                .then(literal("arene").requires(s -> s.hasPermission(2))
                        .then(argument("numero", IntegerArgumentType.integer(1)).executes(SoulLinkCommands::arena)))
                .then(literal("duel").requires(s -> s.hasPermission(2)).executes(SoulLinkCommands::duel))
                .then(literal("stade").requires(s -> s.hasPermission(2)).executes(SoulLinkCommands::stadium))
                .then(literal("debug").requires(s -> s.hasPermission(2))
                        .then(literal("lier").executes(SoulLinkCommands::linkTeams))
                        .then(literal("badges").then(argument("nombre", IntegerArgumentType.integer(0, 8)).executes(SoulLinkCommands::setBadges)))
                        .then(literal("ko").then(argument("place", IntegerArgumentType.integer(1, 6)).executes(SoulLinkCommands::knockOut)))));
    }

    private static int start(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer a = EntityArgument.getPlayer(ctx, "joueur1"), b = EntityArgument.getPlayer(ctx, "joueur2");
        return result(ctx, Adventure.start(ctx.getSource().getServer(), a, b));
    }

    private static int menu(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        if (!ctx.getSource().hasPermission(2)) return fail(ctx, Component.translatable("soullink.host_only"));
        return GameSetup.open(ctx.getSource().getPlayerOrException()) ? 1 : fail(ctx, Component.translatable("soullink.no_client"));
    }

    /** Recolle le stade, par exemple après avoir changé son fichier. */
    private static int stadium(CommandContext<CommandSourceStack> ctx) {
        if (Stadium.missing()) return fail(ctx, Component.translatable("soullink.stadium_missing"));
        if (Matches.busy()) return fail(ctx, Component.translatable("soullink.arena_busy"));
        Stadium.rebuild(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.translatable("soullink.stadium_rebuild"), true);
        return 1;
    }

    private static int pairs(CommandContext<CommandSourceStack> ctx) {
        LinkBook book = LinkState.of(ctx.getSource().getServer()).book();
        if (book.pairs().isEmpty()) return fail(ctx, Component.translatable("soullink.no_pairs"));
        for (LinkBook.Pair p : book.pairs()) {
            ChatFormatting color = p.dead() ? ChatFormatting.DARK_GRAY : p.complete() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY;
            Component line = Component.translatable("soullink.pair_line", LinkEvents.zoneName(p.zone),
                    LinkEvents.name(p, 0), LinkEvents.name(p, 1), p.dead() ? "†" : "").withStyle(color);
            ctx.getSource().sendSuccess(() -> line, false);
        }
        return book.pairs().size();
    }

    private static int arena(CommandContext<CommandSourceStack> ctx) {
        return result(ctx, Matches.arena(ctx.getSource().getServer(), IntegerArgumentType.getInteger(ctx, "numero") - 1));
    }

    private static int duel(CommandContext<CommandSourceStack> ctx) {
        return result(ctx, Matches.duel(ctx.getSource().getServer()));
    }

    private static int setBadges(CommandContext<CommandSourceStack> ctx) {
        LinkState state = LinkState.of(ctx.getSource().getServer());
        state.book().setBadges(IntegerArgumentType.getInteger(ctx, "nombre"));
        state.setDirty();
        ctx.getSource().sendSuccess(() -> Component.translatable("soullink.badges_set", state.book().badges()), true);
        return 1;
    }

    /** Lie les deux équipes actuelles place par place (essais rapides et secours en tournage). */
    private static int linkTeams(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        LinkBook book = LinkState.of(server).book();
        if (!book.started()) return fail(ctx, Component.translatable("soullink.not_started"));
        ServerPlayer a = server.getPlayerList().getPlayer(book.player(0)), b = server.getPlayerList().getPlayer(book.player(1));
        if (a == null || b == null) return fail(ctx, Component.translatable("soullink.need_both"));
        Adventure.linkTeams(a, b);
        return 1;
    }

    private static int knockOut(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Pokemon pokemon = Cobblemon.INSTANCE.getStorage().getParty(ctx.getSource().getPlayerOrException())
                .get(IntegerArgumentType.getInteger(ctx, "place") - 1);
        if (pokemon == null) return fail(ctx, Component.translatable("soullink.empty_slot"));
        pokemon.setCurrentHealth(0);
        return 1;
    }

    private static int result(CommandContext<CommandSourceStack> ctx, Component refusal) {
        return refusal == null ? 1 : fail(ctx, refusal);
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, Component text) {
        ctx.getSource().sendFailure(text);
        return 0;
    }
}
