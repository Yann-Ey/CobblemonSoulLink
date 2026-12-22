# Pièges

- **Deux PNJ dans un même combat peuvent le bloquer.** Cobblemon demande leur choix aux combattants l'un après l'autre et envoie le tour dès que plus personne ne doit choisir. Un PNJ répond aussitôt : si les deux doivent changer de Pokémon au même tour, la demande du second est effacée. `ChampionActor` répond donc au tick suivant.
- `BattleBuilder` ne sait pas faire deux joueurs contre deux PNJ : on passe par `BattleRegistry.startBattle` en `GEN_9_MULTI`.
- **Le serveur de test a une distance de simulation nulle.** Seules les entités du chunk du joueur vivent : un Pokémon envoyé dans le chunk voisin ne finit jamais son animation et le combat reste au tour 0, selon la position tirée au hasard. Les tests fixent donc la distance à 5.
- Un joueur simulé n'a pas de vraie connexion : pour tester une déconnexion, déclencher `ServerPlayConnectionEvents.DISCONNECT`.
