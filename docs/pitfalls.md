# Pièges

- **Deux PNJ dans un même combat peuvent le bloquer.** Cobblemon demande leur choix aux combattants l'un après l'autre et envoie le tour dès que plus personne ne doit choisir. Un PNJ répond aussitôt : si les deux doivent changer de Pokémon au même tour, la demande du second est effacée. `ChampionActor` répond donc au tick suivant.
- `BattleBuilder` ne sait pas faire deux joueurs contre deux PNJ : on passe par `BattleRegistry.startBattle` en `GEN_9_MULTI`.
- **Le serveur de test a une distance de simulation nulle.** Seules les entités du chunk du joueur vivent : un Pokémon envoyé dans le chunk voisin ne finit jamais son animation et le combat reste au tour 0, selon la position tirée au hasard. Les tests fixent donc la distance à 5.
- Un joueur simulé n'a pas de vraie connexion : pour tester une déconnexion, déclencher `ServerPlayConnectionEvents.DISCONNECT`.
- **`RandomBattleAI` bloque un combat en duo** quand il ne reste qu'un Pokémon : elle répond « default » pour la place vide, Showdown refuse, et personne n'est relancé. L'interface des joueurs envoie « pass » ; les tests remplacent donc « default » par « pass ».
- **Angle d'un PNJ :** `moveTo` ne tourne ni le corps ni la tête. Il faut aussi `setYBodyRot` et `setYHeadRot`, sinon il tourne le dos aux joueurs.
- **Noms des Pokémon :** `getString()` côté serveur donne le nom anglais. On garde la clé de traduction, et chaque joueur lit le nom dans sa langue.
- **`RandomBattleAI` pour un joueur simulé** : effacer `willBeSwitchedIn` avant chaque choix, Cobblemon ne le fait que pour ses PNJ. Sinon un Pokémon rappelé de force ne peut plus revenir et le test se bloque une fois sur quelques-unes (vu sur `main` le 22/12). Sans effet pour de vrais joueurs.
- **Dimension ajoutée = monde « expérimental ».** Minecraft affiche alors un avertissement à chaque ouverture en solo. `WorldDimensionsMixin` déclare stable la dimension du stade, et elle seule. Il faut toucher deux endroits : `checkStability` et le compte des dimensions dans `bake`.
- **Le serveur de test ne charge pas la dimension du mod** : `Stadium.level` se rabat sur le ciel du monde normal.
- `-Pduo` avec un jar compilé par un Loom plus récent que celui de ce dépôt : Loom refuse de le lire (« built with a newer version of Loom »). Pour un essai local, changer `Fabric-Loom-Version` dans le manifeste d'une copie du jar.

## Enregistrement toutes les 30 s (2026-12-25)
- Minecraft n'enregistre les joueurs que toutes les 5 min, mais les blocs et coffres en continu. `PlayerSaves` enregistre donc les joueurs et la progression toutes les 30 s, comme Cobblemon ses équipes.
- Les fichiers sont écrits hors du fil du jeu : sur le PC de Yann, `PlayerList.saveAll()` y prenait 41 ms en général, une fois 1,1 s. Attendre la fin de l'écriture (`writing.join()`) avant que Minecraft n'écrive les mêmes.
- Ne pas appeler `saveEverything` à la place : il réécrit aussi les entités et les chunks.
- En solo, l'inventaire de l'hôte est relu dans `level.dat`, pas dans `playerdata`.
- Restent à 5 min : succès, statistiques, objets posés au sol et autres entités. Mettre le jeu en pause en solo enregistre tout.
- Duo et Soul Link sont dans le même profil : Duo laisse Soul Link enregistrer.
