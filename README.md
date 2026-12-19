# AI Dungeon Adventure

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

Jeu d'aventure textuel interactif avec un backend **Ollama local**, développé en Java avec **libGDX**.

## 📜 Licence
Ce projet est sous **licence MIT**. Vous pouvez donc librement utiliser, modifier et distribuer ce code, même dans un cadre commercial, à condition d'inclure une copie de la licence et de l'avis de copyright.

Consultez le fichier [LICENSE](LICENSE) pour plus de détails.

---

## 🎮 Lancer le jeu (Windows 11)

```bash
git clone --branch windows11-port https://github.com/data-Twx/AI-Dungeon-Adventure.git
cd AI-Dungeon-Adventure
# Ollama doit être lancé avec le modèle lfm3-jdr disponible.
.\gradlew desktop:run
```

Par défaut, le jeu contacte Ollama à `http://localhost:11434`. Pour utiliser une autre adresse, définissez `OLLAMA_URL`.

### Configurer la génération d'images

La génération d'images utilise l'API OpenAI Images. Copiez `api.cfg.example` vers `api.cfg`, puis renseignez `OPENAI_API_KEY`. Vous pouvez aussi définir cette clé dans les variables d'environnement. Ne partagez pas et ne versionnez pas votre fichier `api.cfg`.

Les images générées sont enregistrées dans `scenes/` et réutilisées depuis le cache. Au démarrage, le jeu restaure l'image de la dernière partie sauvegardée ou, si nécessaire, la dernière image disponible dans le cache. Pour limiter les appels API :

- Un décor conserve la même image pendant les actions et dialogues. Quitter un lieu puis y revenir recharge son image en cache.
- Un combat utilise une image. Une seule image supplémentaire peut être créée si le combat contre un boss colossal dépasse quatre échanges ou si le joueur utilise un sort ou un artefact marqué trois étoiles dans son inventaire.
- Les attaques ordinaires et les objets d'une ou deux étoiles gardent l'image du combat en cours.

L'illustration est centrée et agrandie selon la taille de la fenêtre.

### Vérifier ou compiler le projet

```powershell
.\gradlew test
.\gradlew build
```

La première commande lance les tests JUnit; la seconde compile et assemble les modules Gradle.

## 🌐 Lancer uniquement le serveur web (sans fenêtre de jeu)

```bash
.\gradlew desktop:runWebServer
```

Le serveur tourne sur **http://localhost:8080**.

### Endpoints de l'API

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/` | Page d'accueil |
| GET | `/health` | État du serveur et backend configuré |
| POST | `/generate?prompt=...` | Génère la suite de l'histoire (historique conservé) |
| POST | `/reset` | Nouvelle partie (reset de l'historique) |

### Exemple

```bash
curl -X POST "http://localhost:8080/generate?prompt=Je sors mon épée et avance dans le couloir sombre"
curl -X POST "http://localhost:8080/reset"
```

## ✨ Fonctionnalités

- **Mode textuel graphique** (libGDX) : zone de narration, champ de saisie, bouton Soumettre
- **Appels Ollama asynchrones** : l'interface ne freeze pas pendant la génération
- **Historique de conversation** : le modèle garde le contexte de toute la partie
- **Actions proposées par le maître du jeu** : choix accessibles via le bouton Actions ou clic droit
- **Inventaire interactif** : chaque objet peut être utilisé individuellement à la décision du joueur
- **Sauvegarde automatique** de la partie dans `save_story.txt` + bouton « Nouvelle partie »
- **Serveur web intégré** NanoHTTPD avec API REST
- Couche optionnelle (désactivée par défaut) : crédits Solidity / NFT Ethereum

## 📁 Structure

```
core/src/com/mygdx/game/    → MainGame, DialogScreen, MistralClient
desktop/src/com/mygdx/game/ → DesktopLauncher, WebServer
```

---
© 2026 [ton pseudo] – Projet sous licence MIT
