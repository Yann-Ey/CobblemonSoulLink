# Tests

Automatiques (`./gradlew test runGametest`) : registre des paires, équipes des 16 champions, évolution et échange, arène 1 gagnée, arène 8 perdue avec toutes les paires, déconnexion en plein combat, duel final sans aucune mort.

## Vu en vrai jeu (22/12/2026 : serveur + deux clients, combats joués par l'interface)
- [x] Capture réelle à deux : la paire se forme, noms en français
- [x] Deuxième capture dans le même biome : la Ball est refusée et retombe au sol
- [x] Arène 1 perdue, puis gagnée : interface à quatre, champions face aux joueurs
- [x] Annonce d'une mort : titre et message chez les deux joueurs
- [x] Duel final : niveau 50, titre, combat en duo

## À voir en vrai jeu
- [ ] Le son d'une mort (les essais tournent sans carte son)
- [ ] Niveau maximum avec des bonbons d'expérience
- [ ] Une vraie partie de huit arènes, et leur difficulté
