<p align="center">
  <img src="docs/logo.png" width="256" alt="Logo de Cobblemon Soul Link">
</p>

# Cobblemon Soul Link

Mod Fabric 1.21.1 pour Cobblemon 1.8.4 : une aventure à deux où les Pokémon sont liés par paires.

- Une capture par joueur et par biome. Les deux captures d'un même biome forment une paire.
- Un Pokémon K.O. est perdu pour toujours, et son âme sœur avec lui. Si elle est en combat, elle le finit puis disparaît.
- Huit arènes, toujours à deux joueurs contre deux champions.
- Arènes et duel final se jouent dans un stade à part, et chacun revient ensuite là où il était.
- L'expérience s'arrête au niveau maximum de la prochaine arène.

Conception : https://claude.ai/artifact/WV48pZLugJaUGH5CamZoiC

## Installer
Fabric API et Cobblemon sont obligatoires. Pour que les champions jouent avec l'IA Run and Bun, ajouter aussi, chez les deux joueurs :
- Cobblemon Duo (dépôt CobblemonDuo)
- l'IA de dresseurs : https://modrinth.com/mod/KWljXemF (version 0.17.1-beta)
- Architectury : https://modrinth.com/mod/architectury-api

Sans eux, le mod marche avec l'IA normale de Cobblemon.

### Le stade
Le fichier du stade n'est pas dans ce dépôt (non redistribuable). Chez celui qui héberge, le copier dans
`config/cobblemonsoullink/arenas/arena.nbt`. Sans lui, les combats ont lieu là où se trouve le premier joueur.

## Jouer
`/soullink` ouvre le menu : choix des deux joueurs, réglages, puis « C'est parti ! ». Pendant l'aventure, le même bouton
lance l'arène suivante, et le duel final après la huitième. Le menu est réservé aux opérateurs (l'hôte d'un monde ouvert avec les commandes).

## Commandes
- `/soullink` : le menu
- `/soullink start <joueur1> <joueur2>` : nouvelle aventure (efface la précédente)
- `/soullink arene <1 à 8>` : lance une arène précise
- `/soullink duel` : duel final au niveau 50, après la 8e arène
- `/soullink stade` : reconstruit le stade
- `/soullink paires` : liste des paires
- `/soullink debug lier` : lie les deux équipes place par place
- `/soullink debug badges <0 à 8>` : fixe le nombre de badges
- `/soullink debug ko <1 à 6>` : met K.O. un Pokémon de son équipe

## À l'écran
Badges en haut. En bas à droite, les deux joueurs reliés par un fil rouge et le nombre de paires en vie. Le fil casse à chaque mort.
La touche H cache ou montre cet affichage (modifiable dans les contrôles). Il se cache tout seul en combat.

## Construire
`./gradlew build` puis `./gradlew runGametest` (combats entiers avec deux joueurs simulés).

## Logo

Deux joueurs enchaînés l'un à l'autre, photographiés dans le jeu avec le Studio photo de [BrollStudio](https://github.com/Yann-Ey/BrollStudio). La chaîne a été faite pour ce mod.
