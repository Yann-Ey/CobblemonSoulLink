# Pièges

- **Deux PNJ dans un même combat peuvent le bloquer.** Cobblemon demande leur choix aux combattants l'un après l'autre et envoie le tour dès que plus personne ne doit choisir. Un PNJ répond aussitôt : si les deux doivent changer de Pokémon au même tour, la demande du second est effacée. `ChampionActor` répond donc au tick suivant.
- `BattleBuilder` ne sait pas faire deux joueurs contre deux PNJ : on passe par `BattleRegistry.startBattle` en `GEN_9_MULTI`.
- Un joueur simulé n'a pas de vraie connexion : pour tester une déconnexion, déclencher `ServerPlayConnectionEvents.DISCONNECT`.
