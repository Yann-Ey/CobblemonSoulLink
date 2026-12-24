package io.github.yanney.cobblemonsoullink.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.yanney.cobblemonsoullink.net.HudPayload;
import io.github.yanney.cobblemonsoullink.net.OpenSetupPayload;
import io.github.yanney.cobblemonsoullink.net.ScenePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;

/** Côté client : menu, scènes, HUD et la touche qui le cache. */
public class SoulLinkClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BattleKey.register();
        BrollMarks.register();
        KeyMapping toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.cobblemonsoullink.hud", InputConstants.KEY_H, "key.categories.cobblemonsoullink"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.consumeClick()) LinkHud.toggle();
        });
        ClientPlayNetworking.registerGlobalReceiver(HudPayload.TYPE, (payload, context) -> LinkHud.update(payload));
        ClientPlayNetworking.registerGlobalReceiver(OpenSetupPayload.TYPE, (payload, context) -> context.client().setScreen(new SetupScreen(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ScenePayload.TYPE, (payload, context) -> {
            Scenes.play(payload);
            BrollMarks.scene(payload);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            LinkHud.update(HudPayload.EMPTY);
            Scenes.clear();
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> LinkHud.render(graphics));
        HudRenderCallback.EVENT.register(Scenes::render);
    }
}
