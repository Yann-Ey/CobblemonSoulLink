# Règles communes à tous les agents

- Stack : Minecraft 1.21.1, Fabric, Java 21, mappings Mojang, Cobblemon 1.8.4. Versions exactes dans `gradle.properties`.
- Textes du jeu : une clé dans `fr_fr.json` **et** `en_us.json` (les deux en français), vérifié par la CI.
- Équilibrage dans `SoulLinkConfig` ou `gyms.json`, jamais en dur dans le code.
- Logique côté serveur ; aucune classe `net.minecraft.client.*` dans `src/main`.
- Toute affirmation sur Minecraft, Fabric ou Cobblemon est vérifiée dans le code ou en jeu.
- Une fonctionnalité arrive avec son test : JUnit pour la logique pure, GameTest pour le jeu. Deux tests qui touchent la partie en cours ont des `batch` différents.
- Maps téléchargées : jamais dans Git.
- Pièges connus : `docs/pitfalls.md`. Décisions : `docs/decisions.md`.
- L'IA des champions et le passage en duo des autres combats viennent du mod Cobblemon Duo : ne pas les recoder ici.
