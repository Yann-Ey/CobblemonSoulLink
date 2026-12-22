package io.github.yanney.cobblemonsoullink.link;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Le registre des paires, sans aucune dépendance au jeu (testé en JUnit).
 * Un Pokémon est suivi par son identifiant unique : il garde son lien après une évolution ou un échange.
 */
public final class LinkBook {
    /** Une paire : l'emplacement 0 est la capture du joueur 1, l'emplacement 1 celle du joueur 2. */
    public static final class Pair {
        public final String zone;
        final UUID[] pokemon = new UUID[2];
        final String[] names = {"", ""};
        boolean dead;
        /** Emplacement du Pokémon tombé en premier : son propriétaire est le responsable. */
        int fallen = -1;

        Pair(String zone) {
            this.zone = zone;
        }

        public UUID pokemon(int slot) { return pokemon[slot]; }
        public String name(int slot) { return names[slot]; }
        public boolean complete() { return pokemon[0] != null && pokemon[1] != null; }
        public boolean dead() { return dead; }
        public int fallen() { return fallen; }

        int slotOf(UUID id) {
            return id.equals(pokemon[0]) ? 0 : id.equals(pokemon[1]) ? 1 : -1;
        }
    }

    private final UUID[] players = new UUID[2];
    private final List<Pair> pairs = new ArrayList<>();
    /** Pokémon perdus mais encore dans une équipe (combat en cours ou propriétaire déconnecté). */
    private final List<UUID> condemned = new ArrayList<>();
    private int badges;

    /** Nouvelle aventure : tout est remis à zéro. */
    public void start(UUID first, UUID second) {
        if (first.equals(second)) throw new IllegalArgumentException("Il faut deux joueurs différents");
        players[0] = first;
        players[1] = second;
        pairs.clear();
        condemned.clear();
        badges = 0;
    }

    public boolean started() { return players[0] != null; }
    public UUID player(int slot) { return players[slot]; }
    public int slotOf(UUID player) { return player.equals(players[0]) ? 0 : player.equals(players[1]) ? 1 : -1; }
    public List<Pair> pairs() { return List.copyOf(pairs); }
    public List<UUID> condemned() { return List.copyOf(condemned); }
    public int badges() { return badges; }
    public void setBadges(int value) { badges = value; }

    public boolean zoneUsed(int slot, String zone) {
        for (Pair p : pairs) if (p.zone.equals(zone) && p.pokemon[slot] != null) return true;
        return false;
    }

    /** Inscrit une capture. Elle complète la capture du partenaire dans le même biome, ou attend la sienne. */
    public Pair capture(int slot, UUID pokemon, String name, String zone) {
        Pair pair = null;
        for (Pair p : pairs) if (p.zone.equals(zone) && p.pokemon[slot] == null) { pair = p; break; }
        if (pair == null) {
            pair = new Pair(zone);
            pairs.add(pair);
        }
        pair.pokemon[slot] = pokemon;
        pair.names[slot] = name;
        // Le partenaire est déjà mort en solo : la nouvelle capture ne peut plus être sauvée par personne.
        if (pair.dead) condemned.add(pokemon);
        return pair;
    }

    /** Met à jour le nom d'un Pokémon suivi (évolution, surnom). */
    public void rename(UUID pokemon, String name) {
        Pair pair = pairOf(pokemon);
        if (pair != null) pair.names[pair.slotOf(pokemon)] = name;
    }

    public Pair pairOf(UUID pokemon) {
        for (Pair p : pairs) if (p.slotOf(pokemon) >= 0) return p;
        return null;
    }

    /** Un Pokémon tombe K.O. : lui et son âme sœur sont condamnés. Renvoie null s'il n'est pas suivi ou déjà perdu. */
    public Pair faint(UUID pokemon) {
        Pair pair = pairOf(pokemon);
        if (pair == null || pair.dead) return null;
        pair.dead = true;
        pair.fallen = pair.slotOf(pokemon);
        for (UUID id : pair.pokemon) if (id != null) condemned.add(id);
        return pair;
    }

    /** Le Pokémon condamné a quitté le jeu. */
    public void buried(UUID pokemon) {
        condemned.remove(pokemon);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (!started()) return tag;
        tag.putUUID("player0", players[0]);
        tag.putUUID("player1", players[1]);
        tag.putInt("badges", badges);
        ListTag list = new ListTag();
        for (Pair p : pairs) {
            CompoundTag t = new CompoundTag();
            t.putString("zone", p.zone);
            for (int i = 0; i < 2; i++) {
                if (p.pokemon[i] != null) t.putUUID("pokemon" + i, p.pokemon[i]);
                t.putString("name" + i, p.names[i]);
            }
            t.putBoolean("dead", p.dead);
            t.putInt("fallen", p.fallen);
            list.add(t);
        }
        tag.put("pairs", list);
        ListTag waiting = new ListTag();
        for (UUID id : condemned) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            waiting.add(t);
        }
        tag.put("condemned", waiting);
        return tag;
    }

    public static LinkBook load(CompoundTag tag) {
        LinkBook book = new LinkBook();
        if (!tag.hasUUID("player0")) return book;
        book.start(tag.getUUID("player0"), tag.getUUID("player1"));
        book.badges = tag.getInt("badges");
        for (Tag raw : tag.getList("pairs", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Pair p = new Pair(t.getString("zone"));
            for (int i = 0; i < 2; i++) {
                if (t.hasUUID("pokemon" + i)) p.pokemon[i] = t.getUUID("pokemon" + i);
                p.names[i] = t.getString("name" + i);
            }
            p.dead = t.getBoolean("dead");
            p.fallen = t.getInt("fallen");
            book.pairs.add(p);
        }
        for (Tag raw : tag.getList("condemned", Tag.TAG_COMPOUND)) book.condemned.add(((CompoundTag) raw).getUUID("id"));
        return book;
    }
}
