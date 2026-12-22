package io.github.yanney.cobblemonsoullink.arena;

import io.github.yanney.cobblemonsoullink.CobblemonSoulLink;
import io.github.yanney.cobblemonsoullink.config.SoulLinkConfig;
import io.github.yanney.cobblemonsoullink.link.LinkState;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Le stade des arènes et du duel final. Son fichier (celui du mod gambling, non redistribuable) reste sur le PC de Yann.
 * Il est collé une fois par monde, un peu à chaque tick, dans une dimension vide où il fait toujours midi :
 * rien ne flotte au-dessus de l'aventure. Tant que le fichier manque, les combats ont lieu là où sont les joueurs.
 */
public final class Stadium {
    private static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, CobblemonSoulLink.id("stade"));

    private static final int FLOOR_Y = 64;
    /** Sans la dimension du mod (retirée par un datapack, serveur de test) : dans le ciel du monde normal. */
    private static final int FALLBACK_Y = 200;
    /** Temps passé à coller par tick (un tick entier en a 50 ms). */
    private static final long PASTE_BUDGET_NANOS = 15_000_000L;
    private static final int LIGHTS_PER_TICK = 200;
    /** Garde le stade chargé pendant le collage : sans joueur sur place, chaque chunk serait déchargé puis relu. */
    private static final TicketType<ChunkPos> TICKET = TicketType.create("cobblemonsoullink_stade", (a, b) -> Long.compare(a.toLong(), b.toLong()));

    private static CompletableFuture<StadiumFile> loading;
    private static Paste paste;
    /** Fichier illisible : on n'insiste pas avant le prochain lancement ou /soullink stade. */
    private static boolean failed;

    private Stadium() {}

    /** Un collage en cours. */
    private static final class Paste {
        final ServerLevel level;
        final BlockPos origin;
        final Vec3i size;
        final StadiumFile file;
        final BlockState[] palette;
        final ArrayDeque<BlockPos> lights = new ArrayDeque<>();
        int next;

        Paste(ServerLevel level, StadiumFile file) {
            this.level = level;
            this.file = file;
            CompoundTag header = file.header();
            ListTag sizes = header.getList("size", Tag.TAG_INT);
            size = new Vec3i(sizes.getInt(0), sizes.getInt(1), sizes.getInt(2));
            int y = Math.max(level.getMinBuildHeight(), Math.min(level.dimension() == DIMENSION ? FLOOR_Y : FALLBACK_Y, level.getMaxBuildHeight() - size.getY()));
            origin = new BlockPos(-size.getX() / 2, y, -size.getZ() / 2);
            ListTag states = header.contains("palettes", Tag.TAG_LIST)
                    ? header.getList("palettes", Tag.TAG_LIST).getList(0) : header.getList("palette", Tag.TAG_COMPOUND);
            HolderGetter<Block> blocks = level.holderLookup(Registries.BLOCK);
            palette = new BlockState[states.size()];
            for (int i = 0; i < palette.length; i++) palette[i] = NbtUtils.readBlockState(blocks, states.getCompound(i));
            // Lumières invisibles en grille : un stade couvert est éclairé comme en plein jour.
            int step = 7;
            for (int dy = 2; dy < size.getY(); dy += 5) {
                for (int dx = step / 2; dx < size.getX(); dx += step) {
                    for (int dz = step / 2; dz < size.getZ(); dz += step) lights.add(origin.offset(dx, dy, dz));
                }
            }
        }

        int chunkRadius() {
            return Math.max(size.getX(), size.getZ()) / 32 + 2;
        }
    }

    // ---------------------------------------------------------------- fichier

    /** Le fichier du stade : dossier du mod, sinon celui que le mod gambling a déjà enregistré. */
    private static Path find() {
        Path config = FabricLoader.getInstance().getConfigDir();
        for (String mod : List.of(CobblemonSoulLink.MOD_ID, "cobblemongamble")) {
            Path file = config.resolve(mod).resolve("arenas").resolve(SoulLinkConfig.get().stadiumFile + ".nbt");
            if (Files.isRegularFile(file)) return file;
        }
        return null;
    }

    /** Le stade est voulu et son fichier est là. */
    public static boolean available() {
        return SoulLinkConfig.get().useStadium && !failed && find() != null;
    }

    /** Le stade est voulu, mais son fichier est introuvable. */
    public static boolean missing() {
        return SoulLinkConfig.get().useStadium && find() == null;
    }

    public static boolean ready(MinecraftServer server) {
        return LinkState.of(server).stadium() != null;
    }

    public static ServerLevel level(MinecraftServer server) {
        ServerLevel own = server.getLevel(DIMENSION);
        return own != null ? own : server.overworld();
    }

    // ---------------------------------------------------------------- collage

    /** Commence à préparer le stade s'il ne l'est pas déjà. */
    public static void prepare(MinecraftServer server) {
        if (loading != null || paste != null || !available() || ready(server)) return;
        Path path = find();
        loading = CompletableFuture.supplyAsync(() -> {
            try {
                return StadiumFile.read(path);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, Util.ioPool());
    }

    /** Recolle le stade (fichier changé, blocs cassés). */
    public static void rebuild(MinecraftServer server) {
        stop();
        LinkState.of(server).setStadium(null);
        prepare(server);
    }

    public static int percent() {
        return paste == null ? 0 : (int) (100L * paste.next / Math.max(1, paste.file.size()));
    }

    /** Oublie le collage en cours ; il reprendra du début au prochain {@link #prepare}. */
    public static void stop() {
        if (paste != null) ticket(false);
        paste = null;
        loading = null;
        failed = false;
    }

    public static void tick(MinecraftServer server) {
        try {
            if (loading != null && loading.isDone()) {
                StadiumFile file = loading.join();
                loading = null;
                paste = new Paste(level(server), file);
                ticket(true);
                CobblemonSoulLink.LOGGER.info("Stade : collage de {} blocs en {}", file.size(), paste.origin.toShortString());
            }
            if (paste != null) advance(server);
        } catch (RuntimeException e) {
            CobblemonSoulLink.LOGGER.error("Stade impossible à coller, les combats auront lieu sur place", e);
            stop();
            failed = true;
        }
    }

    private static void advance(MinecraftServer server) {
        long until = System.nanoTime() + PASTE_BUDGET_NANOS;
        while (paste.next < paste.file.size()) {
            place(paste.next++);
            if ((paste.next & 255) == 0 && System.nanoTime() > until) return;
        }
        // Niveau 11 et pas 15 : au-dessus, la lumière fait fondre la glace du plafond.
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11);
        for (int i = 0; i < LIGHTS_PER_TICK && !paste.lights.isEmpty(); i++) {
            BlockPos pos = paste.lights.poll();
            if (paste.level.getBlockState(pos).isAir()) paste.level.setBlock(pos, light, Block.UPDATE_CLIENTS);
        }
        if (!paste.lights.isEmpty()) return;
        LinkState.of(server).setStadium(center());
        ticket(false);
        paste = null;
        CobblemonSoulLink.LOGGER.info("Stade prêt");
    }

    private static void place(int index) {
        short[] p = paste.file.pos();
        BlockPos pos = paste.origin.offset(p[index * 3], p[index * 3 + 1], p[index * 3 + 2]);
        BlockState state = paste.palette[Short.toUnsignedInt(paste.file.state()[index])];
        CompoundTag content = paste.file.nbt().get(index);
        if (content == null && paste.level.getBlockState(pos) == state) return;
        // Pas de mise à jour des voisins : les formes viennent déjà du fichier.
        paste.level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockEntity entity = content == null ? null : paste.level.getBlockEntity(pos);
        if (entity == null) return;
        CompoundTag nbt = content.copy();
        nbt.putInt("x", pos.getX());
        nbt.putInt("y", pos.getY());
        nbt.putInt("z", pos.getZ());
        entity.loadWithComponents(nbt, paste.level.registryAccess());
        entity.setChanged();
    }

    /** Centre du terrain : la place enregistrée avec le stade, sinon le bloc le plus haut au milieu. */
    private static Vec3 center() {
        CompoundTag header = paste.file.header();
        if (header.contains("CobblemonGambleSpawnX")) {
            return Vec3.atLowerCornerOf(paste.origin).add(header.getDouble("CobblemonGambleSpawnX"),
                    header.getDouble("CobblemonGambleSpawnY"), header.getDouble("CobblemonGambleSpawnZ"));
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(0, paste.origin.getY() + paste.size.getY(), 0);
        while (pos.getY() > paste.origin.getY() && paste.level.getBlockState(pos.below()).getCollisionShape(paste.level, pos.below()).isEmpty()) {
            pos.move(0, -1, 0);
        }
        return Vec3.atBottomCenterOf(pos);
    }

    private static void ticket(boolean add) {
        ChunkPos center = new ChunkPos(0, 0);
        if (add) paste.level.getChunkSource().addRegionTicket(TICKET, center, paste.chunkRadius(), center);
        else paste.level.getChunkSource().removeRegionTicket(TICKET, center, paste.chunkRadius(), center);
    }
}
