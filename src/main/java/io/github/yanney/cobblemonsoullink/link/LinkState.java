package io.github.yanney.cobblemonsoullink.link;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Sauvegarde du registre des paires avec le monde. */
public final class LinkState extends SavedData {
    private static final String NAME = "cobblemonsoullink";
    private final LinkBook book;

    private LinkState(LinkBook book) {
        this.book = book;
    }

    public static LinkState of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(
                () -> new LinkState(new LinkBook()),
                (tag, registries) -> new LinkState(LinkBook.load(tag)), null), NAME);
    }

    public LinkBook book() {
        return book;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge(book.save());
    }
}
