package io.github.yanney.cobblemonsoullink.command;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.yanney.cobblemonsoullink.arena.ArenaBattle;
import io.github.yanney.cobblemonsoullink.arena.FinalDuel;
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

/** /soullink start | paires | arene | duel | debug … */
public final class SoulLinkCommands {
    private SoulLinkCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("soullink")
                .then(literal("paires").executes(SoulLinkCommands::pairs))
                .then(literal("start").requires(s -> s.hasPermission(2))
                        .then(argument("joueur1", EntityArgument.player())
                                .then(argument("joueur2", EntityArgument.player()).executes(SoulLinkCommands::start))))
                .then(literal("arene").requires(s -> s.hasPermission(2))
                        .then(argument("numero", IntegerArgumentType.integer(1)).executes(SoulLinkCommands::arena)))
                .then(literal("duel").requires(s -> s.hasPermission(2)).executes(SoulLinkCommands::duel))
                .then(literal("debug").requires(s -> s.hasPermission(2))
                        .then(literal("lier").executes(SoulLinkCommands::linkTeams))
                        .then(literal("badges").then(argument("nombre", IntegerArgumentType.integer(0, 8)).executes(SoulLinkCommands::setBadges)))
                        .then(literal("ko").then(argument("place", IntegerArgumentType.integer(1, 6)).executes(SoulLinkCommands::knockOut)))));
    }

    private static int start(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer a = EntityArgument.getPlayer(ctx, "joueur1"), b = EntityArgument.getPlayer(ctx, "joueur2");
        if (a == b) return fail(ctx, Component.translatable("soullink.need_two"));
        LinkState state = LinkState.of(ctx.getSource().getServer());
        state.book().start(a.getUUID(), b.getUUID());
        state.setDirty();
        ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("soullink.started",
                a.getDisplayName(), b.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        return 1;
    }

    private static int pairs(CommandContext<CommandSourceStack> ctx) {
        LinkBook book = LinkState.of(ctx.getSource().getServer()).book();
        if (book.pairs().isEmpty()) return fail(ctx, Component.translatable("soullink.no_pairs"));
        for (LinkBook.Pair p : book.pairs()) {
            ChatFormatting color = p.dead() ? ChatFormatting.DARK_GRAY : p.complete() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY;
            Component line = Component.translatable("soullink.pair_line", LinkEvents.zoneName(p.zone),
                    p.name(0).isEmpty() ? "?" : p.name(0), p.name(1).isEmpty() ? "?" : p.name(1), p.dead() ? "†" : "").withStyle(color);
            ctx.getSource().sendSuccess(() -> line, false);
        }
        return book.pairs().size();
    }

    private static int arena(CommandContext<CommandSourceStack> ctx) {
        Component refusal = ArenaBattle.start(ctx.getSource().getServer(), IntegerArgumentType.getInteger(ctx, "numero") - 1);
        return refusal == null ? 1 : fail(ctx, refusal);
    }

    private static int duel(CommandContext<CommandSourceStack> ctx) {
        Component refusal = FinalDuel.start(ctx.getSource().getServer());
        return refusal == null ? 1 : fail(ctx, refusal);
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
        for (int slot = 0; slot < 2; slot++) {
            ServerPlayer p = server.getPlayerList().getPlayer(book.player(slot));
            if (p == null) return fail(ctx, Component.translatable("soullink.need_both"));
            for (int i = 0; i < 6; i++) {
                Pokemon pokemon = Cobblemon.INSTANCE.getStorage().getParty(p).get(i);
                if (pokemon != null) LinkEvents.capture(p, pokemon, "cobblemonsoullink:place_" + (i + 1));
            }
        }
        return 1;
    }

    private static int knockOut(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Pokemon pokemon = Cobblemon.INSTANCE.getStorage().getParty(ctx.getSource().getPlayerOrException())
                .get(IntegerArgumentType.getInteger(ctx, "place") - 1);
        if (pokemon == null) return fail(ctx, Component.translatable("soullink.empty_slot"));
        pokemon.setCurrentHealth(0);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, Component text) {
        ctx.getSource().sendFailure(text);
        return 0;
    }
}
