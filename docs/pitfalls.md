# Pièges

- **Deux PNJ dans un même combat peuvent le bloquer.** Cobblemon demande leur choix aux combattants l'un après l'autre et envoie le tour dès que plus personne ne doit choisir. Un PNJ répond aussitôt : si les deux doivent changer de Pokémon au même tour, la demande du second est effacée. `ChampionActor` répond donc au tick suivant.
- `BattleBuilder` ne sait pas faire deux joueurs contre deux PNJ : on passe par `BattleRegistry.startBattle` en `GEN_9_MULTI`.
- **Le serveur de test a une distance de simulation nulle.** Seules les entités du chunk du joueur vivent : un Pokémon envoyé dans le chunk voisin ne finit jamais son animation et le combat reste au tour 0, selon la position tirée au hasard. Les tests fixent donc la distance à 5.
- Un joueur simulé n'a pas de vraie connexion : pour tester une déconnexion, déclencher `ServerPlayConnectionEvents.DISCONNECT`.
- **`RandomBattleAI` bloque un combat en duo** quand il ne reste qu'un Pokémon : elle répond « default » pour la place vide, Showdown refuse, et personne n'est relancé. L'interface des joueurs envoie « pass » ; les tests remplacent donc « default » par « pass ».
- **Angle d'un PNJ :** `moveTo` ne tourne ni le corps ni la tête. Il faut aussi `setYBodyRot` et `setYHeadRot`, sinon il tourne le dos aux joueurs.
- **Noms des Pokémon :** `getString()` côté serveur donne le nom anglais. On garde la clé de traduction, et chaque joueur lit le nom dans sa langue.
- **`RandomBattleAI` pour un joueur simulé** : effacer `willBeSwitchedIn` avant chaque choix, Cobblemon ne le fait que pour ses PNJ. Sinon un Pokémon rappelé de force ne peut plus revenir et le test se bloque une fois sur quelques-unes (vu sur `main` le 22/12). Sans effet pour de vrais joueurs.
