# AI Dungeon Adventure

Jeu d'aventure textuel interactif propulsé par l'API **Mistral**, développé en Java avec **libGDX**.

## 🎮 Lancer le jeu (Windows 11)

```bash
git clone --branch windows11-port https://github.com/data-Twx/AI-Dungeon-Adventure.git
cd AI-Dungeon-Adventure
$env:MISTRAL_API_KEY = "votre_cle_api_mistral"
.\gradlew desktop:run
```

## 🌐 Lancer uniquement le serveur web (sans fenêtre de jeu)

```bash
$env:MISTRAL_API_KEY = "votre_cle_api_mistral"
.\gradlew desktop:runWebServer
```

Le serveur tourne sur **http://localhost:8080**.

### Endpoints de l'API

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/` | Page d'accueil |
| GET | `/health` | État du serveur + vérification de la clé API |
| POST | `/generate?prompt=...` | Génère la suite de l'histoire (historique conservé) |
| POST | `/reset` | Nouvelle partie (reset de l'historique) |

### Exemple

```bash
curl -X POST "http://localhost:8080/generate?prompt=Je sors mon épée et avance dans le couloir sombre"
curl -X POST "http://localhost:8080/reset"
```

## ✨ Fonctionnalités

- **Mode textuel graphique** (libGDX) : zone de narration, champ de saisie, bouton Soumettre
- **Appels Mistral asynchrones** : l'interface ne freeze pas pendant la génération
- **Historique de conversation** : le modèle garde le contexte de toute la partie
- **Sauvegarde automatique** de la partie dans `save_story.txt` + bouton « Nouvelle partie »
- **Serveur web intégré** NanoHTTPD avec API REST
- Couche optionnelle (désactivée par défaut) : crédits Solidity / NFT Ethereum

## 📁 Structure

```
core/src/com/mygdx/game/    → MainGame, DialogScreen, MistralClient
desktop/src/com/mygdx/game/ → DesktopLauncher, WebServer
```
