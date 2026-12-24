package io.github.yanney.cobblemonsoullink.client;

import io.github.yanney.cobblemonsoullink.net.ScenePayload;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.function.BiConsumer;

/** Annonce les grands moments de la partie au mod B-roll, qui les marque pour le montage. Sans lui, il ne se passe rien. */
final class BrollMarks {
    private BrollMarks() {}

    static void register() {
        // Une âme liée ou perdue ne s'annonce que dans le chat.
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            switch (key(message)) {
                case "soullink.linked" -> mark(message, false);
                case "soullink.death", "soullink.death_alone" -> mark(message, true);
                default -> {}
            }
        });
    }

    static void scene(ScenePayload scene) {
        switch (scene.kind()) {
            case ScenePayload.SIGN, ScenePayload.HALL -> mark(scene.title(), true);
            case ScenePayload.VERSUS -> mark(scene.title().getString() + " : " + scene.subtitle().getString(), false);
            default -> {}
        }
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    private static void mark(Component name, boolean big) {
        mark(name.getString(), big);
    }

    @SuppressWarnings("unchecked")
    private static void mark(String name, boolean big) {
        if (FabricLoader.getInstance().getObjectShare().get("brollstudio:moment") instanceof BiConsumer<?, ?> moment) {
            ((BiConsumer<String, Boolean>) moment).accept(name, big);
        }
    }
}
