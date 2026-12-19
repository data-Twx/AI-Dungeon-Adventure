# Directives du dépôt

## Structure du projet

Le dépôt est une application Java 17 avec Gradle et libGDX. Le code actif du jeu se trouve dans `core/src/com/mygdx/game/`; les écrans et la logique de partie sont notamment dans `DialogScreen.java`, et la génération d’images dans `utils/GeminiImageGenerator.java`. Le module `desktop/src/` contient le lanceur et le serveur web. Les ressources graphiques sont dans `core/assets/` et `assets/`. Les tests JUnit se trouvent dans `core/src/test/java/`.

Le module `core/build.gradle` définit explicitement `core/src/com/mygdx/game` comme source et exclut `imagegenerator/**`. Vérifiez cette configuration avant d’ajouter ou de déplacer des classes; des fichiers sous `core/src/main/java` peuvent ne pas être compilés par le jeu.

## Commandes de développement

Depuis la racine du dépôt sous Windows :

- ` .\gradlew desktop:run` lance le jeu.
- ` .\gradlew desktop:runWebServer` lance le serveur web seul sur le port 8080.
- ` .\gradlew test` exécute les tests JUnit.
- ` .\gradlew build` compile et assemble les modules.

Ollama doit être démarré avec le modèle configuré pour le jeu. Les clés des services d’images se configurent localement dans `api.cfg` (voir `api.cfg.example`) ou dans les variables d’environnement. Ne versionnez jamais de clé.

## Style et tests

Utilisez Java 17 et une indentation de quatre espaces, conformément aux fichiers Gradle et aux classes existantes. Gardez les responsabilités réseau dans les clients de service et ne bloquez pas le fil d’affichage libGDX : la génération de scène utilise un exécuteur en arrière-plan. Nommez les tests `*Test.java`; les tests existants utilisent JUnit 4. Ajoutez ou mettez à jour un test quand vous modifiez l’extraction de réponse, le cache d’image ou la logique de partie.

## Commits et demandes de fusion

L’historique local visible contient des sujets courts à l’impératif, par exemple `Use pixel font throughout game UI`. Gardez les commits concis et descriptifs. Une demande de fusion doit résumer le changement, mentionner les commandes de vérification exécutées et inclure des captures d’écran pour toute modification visible dans le jeu.
