package io.github.yanney.cobblemonsoullink.client;

import com.cobblemon.mod.common.client.CobblemonClient;
import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import io.github.yanney.cobblemonsoullink.net.HudPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.UUID;

/**
 * HUD minimal : les badges en haut, et en bas à droite les deux têtes reliées par un fil rouge avec le nombre de
 * paires en vie. Le fil casse quelques secondes quand une paire meurt.
 */
public final class LinkHud {
    private static final int BADGE = 12, BADGE_GAP = 3, HEAD = 8, THREAD = 26, MARGIN = 6;
    private static final int GOLD = 0xFFFFD84A, RED = 0xFFE0383C, SHADOW = 0xFF1E1512, GREY = 0xFF8A7F7A;
    private static final long BROKEN_MILLIS = 4000;
    private static final Set<String> TYPES = Set.of("rock", "grass", "ghost", "water", "steel", "ice", "electric", "mixed");

    private static HudPayload state = HudPayload.EMPTY;
    private static boolean visible = true;
    private static long brokenUntil;

    private LinkHud() {}

    public static void toggle() {
        visible = !visible;
    }

    public static void update(HudPayload next) {
        // Même aventure et une perte de plus : le fil casse.
        if (next.players().equals(state.players()) && next.dead() > state.dead()) brokenUntil = Util.getMillis() + BROKEN_MILLIS;
        state = next;
    }

    public static void render(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        if (!visible || state.players().size() != 2 || client.options.hideGui || client.getDebugOverlay().showDebugScreen()) return;
        // En combat, l'interface de Cobblemon occupe ces deux coins.
        if (CobblemonClient.INSTANCE.getBattle() != null || Scenes.playing()) return;
        badges(g);
        link(g, client);
    }

    private static void badges(GuiGraphics g) {
        int count = state.gyms().size();
        int x = (g.guiWidth() - count * (BADGE + BADGE_GAP) + BADGE_GAP) / 2;
        for (int i = 0; i < count; i++, x += BADGE + BADGE_GAP) {
            String type = TYPES.contains(state.gyms().get(i)) ? state.gyms().get(i) : "mixed";
            if (i >= state.badges()) g.setColor(0.16f, 0.12f, 0.10f, 0.75f);
            g.blit(ResourceLocation.fromNamespaceAndPath(CobblemonSoulLink.MOD_ID, "textures/gui/badges/" + type + ".png"),
                    x, 4, 0, 0, BADGE, BADGE, BADGE, BADGE);
            g.setColor(1, 1, 1, 1);
        }
    }

    private static void link(GuiGraphics g, Minecraft client) {
        int width = HEAD * 2 + THREAD + 4;
        int x = g.guiWidth() - MARGIN - width, y = g.guiHeight() - MARGIN - HEAD;
        head(g, client, state.players().get(0), x, y);
        head(g, client, state.players().get(1), x + width - HEAD, y);
        long now = Util.getMillis();
        boolean broken = now < brokenUntil;
        int start = x + HEAD + 2;
        for (int i = 0; i < THREAD; i++) {
            int fromEdge = Math.min(i, THREAD - 1 - i);
            if (broken && fromEdge > THREAD / 2 - 4) continue;
            // Fil tendu qui ondule doucement ; cassé, les deux bouts pendent.
            int dy = broken ? fromEdge * fromEdge / 22 : (int) Math.round(Math.sin(i * 0.45 + now / 500.0) * 1.2);
            int py = y + HEAD / 2 + dy;
            g.fill(start + i, py, start + i + 1, py + 2, SHADOW);
            g.fill(start + i, py, start + i + 1, py + 1, broken ? GREY : RED);
        }
        String alive = String.valueOf(state.alive());
        g.drawString(client.font, alive, x + (width - client.font.width(alive)) / 2, y - 8, broken ? RED : GOLD, true);
    }

    private static void head(GuiGraphics g, Minecraft client, UUID player, int x, int y) {
        PlayerInfo info = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(player);
        PlayerSkin skin = info == null ? DefaultPlayerSkin.get(player) : info.getSkin();
        g.fill(x - 1, y - 1, x + HEAD + 1, y + HEAD + 1, SHADOW);
        PlayerFaceRenderer.draw(g, skin, x, y, HEAD);
    }
}
