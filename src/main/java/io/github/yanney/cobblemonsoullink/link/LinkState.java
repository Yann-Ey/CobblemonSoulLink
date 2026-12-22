package io.github.yanney.cobblemonsoullink.link;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Sauvegarde avec le monde : le registre des paires, le stade déjà collé et la place des joueurs avant le stade. */
public final class LinkState extends SavedData {
    private static final String NAME = "cobblemonsoullink";
    private final LinkBook book;
    private Vec3 stadium;
    private final Map<UUID, Place> places = new HashMap<>();

    private record Place(ResourceLocation dimension, Vec3 at, float yaw, float pitch) {
        CompoundTag save() {
            CompoundTag tag = write(at);
            tag.putString("dimension", dimension.toString());
            tag.putFloat("yaw", yaw);
            tag.putFloat("pitch", pitch);
            return tag;
        }

        static Place load(CompoundTag tag) {
            return new Place(ResourceLocation.parse(tag.getString("dimension")), read(tag), tag.getFloat("yaw"), tag.getFloat("pitch"));
        }
    }

    private LinkState(LinkBook book) {
        this.book = book;
    }

    public static LinkState of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(
                () -> new LinkState(new LinkBook()), LinkState::load, null), NAME);
    }

    private static LinkState load(CompoundTag tag, HolderLookup.Provider registries) {
        LinkState state = new LinkState(LinkBook.load(tag));
        if (tag.contains("stadium")) state.stadium = read(tag.getCompound("stadium"));
        CompoundTag saved = tag.getCompound("places");
        for (String id : saved.getAllKeys()) state.places.put(UUID.fromString(id), Place.load(saved.getCompound(id)));
        return state;
    }

    public LinkBook book() {
        return book;
    }

    /** Centre du terrain du stade, ou null s'il n'est pas encore collé. */
    public Vec3 stadium() {
        return stadium;
    }

    public void setStadium(Vec3 center) {
        stadium = center;
        setDirty();
    }

    /** Retient où est le joueur avant de l'emmener au stade (sans effet s'il y est déjà). */
    public void rememberPlace(ServerPlayer p) {
        if (places.containsKey(p.getUUID())) return;
        places.put(p.getUUID(), new Place(p.serverLevel().dimension().location(), p.position(), p.getYRot(), p.getXRot()));
        setDirty();
    }

    /** Ramène le joueur où il était avant le stade, s'il en vient. */
    public void bringBack(ServerPlayer p) {
        Place place = places.remove(p.getUUID());
        if (place == null) return;
        setDirty();
        ServerLevel level = p.server.getLevel(ResourceKey.create(Registries.DIMENSION, place.dimension()));
        if (level == null) p.teleportTo(p.server.overworld(), 0.5, p.server.overworld().getSharedSpawnPos().getY(), 0.5, 0, 0);
        else p.teleportTo(level, place.at().x, place.at().y, place.at().z, place.yaw(), place.pitch());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.merge(book.save());
        if (stadium != null) tag.put("stadium", write(stadium));
        CompoundTag saved = new CompoundTag();
        places.forEach((id, place) -> saved.put(id.toString(), place.save()));
        tag.put("places", saved);
        return tag;
    }

    private static CompoundTag write(Vec3 at) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("x", at.x);
        tag.putDouble("y", at.y);
        tag.putDouble("z", at.z);
        return tag;
    }

    private static Vec3 read(CompoundTag tag) {
        return new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
    }
}
