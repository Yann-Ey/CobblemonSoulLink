# Tests

Automatiques (`./gradlew test runGametest`) : registre des paires, équipes des 16 champions, évolution et échange, arène 1 gagnée, arène 8 perdue avec toutes les paires, déconnexion en plein combat, duel final sans aucune mort, arène et duel au stade avec retour de chacun à sa place.

Avec l'IA des champions : `./gradlew runGametest -Pduo=<chemin du jar Cobblemon Duo>` (télécharge aussi rbrctai et Architectury). Le test vérifie que les champions ont bien quitté l'IA de Cobblemon.

## Vu en vrai jeu (22/12/2026 : serveur + deux clients, combats joués par l'interface)
- [x] Capture réelle à deux : la paire se forme, noms en français
- [x] Deuxième capture dans le même biome : la Ball est refusée et retombe au sol
- [x] Arène 1 perdue, puis gagnée : interface à quatre, champions face aux joueurs
- [x] Annonce d'une mort : titre et message chez les deux joueurs
- [x] Duel final : niveau 50, titre, combat en duo
- [x] Arène 1 avec Cobblemon Duo : les champions utilisent l'IA Run and Bun

- [x] Menu : réglages, « C'est parti ! », « Arène 1 », « Duel final »
- [x] Stade de 330 000 blocs (faux stade de même format) : collé en 2 s, écran de duel, arène 1, duel final, Panthéon, retour au point de départ
- [x] Monde rouvert en solo avec la dimension du stade : pas d'avertissement « expérimental », paires et badges gardés

## À voir en vrai jeu
- [ ] Le vrai stade, qui n'existe que sur le PC de Yann
- [ ] Le son d'une mort (les essais tournent sans carte son)
- [ ] Champions sur un terrain en pente
- [ ] Niveau maximum avec des bonbons d'expérience
- [ ] Une vraie partie de huit arènes, et leur difficulté
