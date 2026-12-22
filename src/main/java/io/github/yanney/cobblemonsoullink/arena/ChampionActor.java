package io.github.yanney.cobblemonsoullink.arena;

import com.cobblemon.mod.common.battles.ai.StrongBattleAI;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.entity.npc.NPCBattleActor;
import com.cobblemon.mod.common.entity.npc.NPCEntity;

import java.util.List;

/**
 * Un champion en combat. Il répond au tick suivant la demande, jamais pendant.
 * Cobblemon demande leur choix aux combattants l'un après l'autre et envoie tout dès que plus personne ne doit choisir :
 * un PNJ qui répond aussitôt fait partir le tour avant que les suivants soient interrogés, et leur demande est effacée.
 * Le combat reste alors bloqué (cas réel : les deux champions perdent leur Pokémon au même tour).
 */
final class ChampionActor extends NPCBattleActor {
    private boolean asked;

    // Cobblemon Duo remplace cette IA par la sienne (façon Run and Bun) quand il est installé.
    ChampionActor(NPCEntity npc, List<? extends BattlePokemon> team, int skill) {
        super(npc, team, skill, new StrongBattleAI(skill));
    }

    @Override
    public void onChoiceRequested() {
        asked = true;
    }

    /** Appelé à chaque tick du serveur : répond à la demande en attente. */
    void answer() {
        if (!asked) return;
        asked = false;
        if (getRequest() != null && getMustChoose()) super.onChoiceRequested();
    }
}
