package io.github.yanney.cobblemonsoullink.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.yanney.cobblemonsoullink.net.HudPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;

/** Côté client : le HUD et la touche qui le cache. */
public class SoulLinkClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BattleKey.register();
        KeyMapping toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.cobblemonsoullink.hud", InputConstants.KEY_H, "key.categories.cobblemonsoullink"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.consumeClick()) LinkHud.toggle();
        });
        ClientPlayNetworking.registerGlobalReceiver(HudPayload.TYPE, (payload, context) -> LinkHud.update(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> LinkHud.update(HudPayload.EMPTY));
        HudRenderCallback.EVENT.register((graphics, delta) -> LinkHud.render(graphics));
    }
}
