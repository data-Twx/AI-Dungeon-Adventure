# AI Dungeon Adventure

Jeu d'aventure textuel avec génération d'histoires par l'API Mistral. La branche `windows11-port` contient une application desktop libGDX et un petit serveur HTTP local.

## Prérequis

- Windows 11 (ou un autre système prenant en charge LWJGL)
- Java 17
- Une clé API Mistral pour la génération d'histoires

## Configuration et lancement

Dans PowerShell, définissez la clé API puis lancez l'application desktop :

```powershell
$env:MISTRAL_API_KEY = "votre_clef_api_mistral"
.\gradlew.bat :desktop:run
```

Le wrapper Gradle télécharge automatiquement la version requise et les dépendances lors du premier lancement. L'application démarre le serveur HTTP sur le port `8080`.

## Serveur HTTP

- `GET http://localhost:8080/` affiche les instructions.
- `POST http://localhost:8080/generate?prompt=Votre%20prompt` génère une histoire et renvoie un objet JSON contenant `story`.

Exemple PowerShell :

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/generate?prompt=Une%20aventure%20dans%20un%20donjon"
```

## Build et tests

```powershell
.\gradlew.bat test
.\gradlew.bat :desktop:installDist
```

L'application desktop et le code commun se trouvent dans `desktop/` et `core/`. Cette branche ne contient pas de module Android.
