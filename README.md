# 🌟 AI Dungeon Adventure

**Un jeu d'aventure textuel où l'histoire est générée dynamiquement par une IA en fonction des choix du joueur.**

![GitHub repo size](https://img.shields.io/github/repo-size/data-Twx/AI-Dungeon-Adventure)
![GitHub stars](https://img.shields.io/github/stars/data-Twx/AI-Dungeon-Adventure?style=social)
![GitHub forks](https://img.shields.io/github/forks/data-Twx/AI-Dungeon-Adventure?style=social)

---

## 📌 Description

**AI Dungeon Adventure** est un jeu d'aventure textuel innovant où l'histoire se génère dynamiquement grâce à une IA. Les joueurs explorent des mondes fantastiques, prennent des décisions qui influencent le récit, et peuvent même créer leurs propres histoires pour les partager avec la communauté.

Ce projet est conçu pour être **accessible, social et créatif**, tout en exploitant les dernières avancées en IA pour offrir une expérience unique.

---

## 🎮 Fonctionnalités

### 🌍 Expérience de jeu
- **Histoire générée par IA** : Chaque partie est unique grâce à une IA qui adapte l'histoire en temps réel.
- **Système de choix** : Les décisions du joueur influencent le déroulement de l'histoire et les fins possibles.
- **Mode solo et multijoueur** : Jouez seul ou en coopération avec des amis pour explorer des donjons ou des quêtes.
- **Mode "Créateur"** : Écrivez vos propres histoires et partagez-les avec la communauté.

### 🛠️ Fonctionnalités avancées
- **Génération procédurale** : Les quêtes, personnages et événements sont générés dynamiquement.
- **Système de progression** : Déverrouillez de nouvelles classes, objets et mondes en progressant dans le jeu.
- **Partage communautaire** : Publiez vos histoires créées et découvrez celles des autres joueurs.
- **Personnalisation** : Modifiez l'apparence de votre personnage et l'ambiance de l'histoire.

### 📱 Plateformes
- **Android** : Optimisé pour une expérience fluide sur mobile.
- **Windows 11** : **Nouveau !** Version desktop avec serveur web intégré pour une expérience enrichie.
- **Web** : Version accessible via navigateur pour une expérience multiplateforme.

---

## 🚀 Installation et lancement (Windows 11)

### Prérequis
- **Java 17+** : Pour compiler et exécuter le projet.
- **Librairies** :
  - `libGDX` : Pour le développement du jeu.
  - `OkHttp` : Pour les appels API à Mistral.
  - `JSON` : Pour la gestion des données JSON.
  - `NanoHTTPD` : Pour le serveur web intégré (déjà inclus dans le projet).

---

### Cloner le dépôt
```bash
git clone https://github.com/data-Twx/AI-Dungeon-Adventure.git
cd AI-Dungeon-Adventure
```

---

### Configuration du projet (Windows 11)

#### 1. Clé API Mistral
Pour utiliser la génération d'histoire via l'API Mistral, vous devez définir une variable d'environnement :

##### Sur Windows (PowerShell)
```powershell
$env:MISTRAL_API_KEY="votre_clef_api_mistral_ici"
```

##### Sur macOS/Linux (Terminal)
```bash
export MISTRAL_API_KEY="votre_clef_api_mistral_ici"
```

##### Dans IntelliJ IDEA
1. Allez dans **Run** > **Edit Configurations**. 
2. Sélectionnez votre configuration de lancement.
3. Ajoutez une variable d'environnement :
   - **Nom** : `MISTRAL_API_KEY`
   - **Valeur** : `votre_clef_api_mistral_ici`

##### Dans Eclipse
1. Allez dans **Run** > **Run Configurations**. 
2. Sélectionnez votre configuration.
3. Dans l'onglet **Environment**, ajoutez une nouvelle variable :
   - **Name** : `MISTRAL_API_KEY`
   - **Value** : `votre_clef_api_mistral_ici`

#### 2. Dépendances
Ajoutez les dépendances suivantes dans votre `build.gradle` :

```gradle
dependencies {
    implementation 'com.squareup.okhttp3:okhttp:4.12.0'
    implementation 'org.json:json:20231013'
}
```

---

### Lancer le jeu (Windows 11)
1. Ouvrez le projet dans **Android Studio** ou votre IDE préféré.
2. Sélectionnez le module **`desktop`** dans la configuration de lancement.
3. Lancez l'application.
4. Le **serveur web intégré** démarre automatiquement sur le port `8080`.
5. Accédez à l'interface via un navigateur : **`http://localhost:8080`** ou lancez directement le jeu.

---

## 🌐 Serveur Web Intégré (Nouveauté Windows 11)

Le serveur web intégré permet d'interagir avec le jeu via une API locale. Voici comment l'utiliser :

### 📌 Fonctionnalités du serveur
- **Interface basique** : Accédez à `http://localhost:8080` pour voir les instructions.
- **API REST** : Envoyez des requêtes POST à `http://localhost:8080/generate?prompt=VOTRE_PROMPT` pour générer une histoire.
- **Réponse JSON** : Recevez une histoire générée en temps réel.

### 🔧 Exemple d'utilisation
#### Avec `curl`
```bash
curl -X POST "http://localhost:8080/generate?prompt=Une aventure dans un donjon magique"
```
**Réponse attendue** :
```json
{
  "story": "Il était une fois un héros courageux qui entra dans un donjon rempli de mystères..."
}
```

---

## 📂 Structure du projet (Windows 11)

```bash
AI-Dungeon-Adventure/
├── android/                  # Code spécifique à Android
│   ├── src/
│   └── build.gradle
├── core/                     # Code commun (moteur de jeu, logique)
│   ├── src/
│   │   ├── com/mygdx/game/
│   │   │   ├── MainGame.java
│   │   │   ├── DialogScreen.java
│   │   │   ├── MistralClient.java  # Nouveau : Gestion des appels à l'API Mistral
├── desktop/                  # Code spécifique à Windows 11 (serveur web intégré)
│   ├── src/
│   └── build.gradle
├── assets/                   # Ressources (images, sons, polices)
├── build.gradle              # Fichier de configuration Gradle
└── README.md                 # Ce fichier
```

---

## 🤖 IA et Génération d'histoire

### Utilisation de l'API Mistral
Le jeu utilise désormais **l'API Mistral** pour générer des histoires dynamiques. Voici comment ça fonctionne :

#### 1. **MistralClient.java**
Ce fichier gère les appels à l'API Mistral. Il est intégré dans `DialogScreen.java` pour générer des histoires en temps réel.

#### 2. **Exemple d'intégration**
Dans `DialogScreen.java`, l'utilisateur saisit un choix ou une action, et l'API Mistral génère une suite cohérente à l'histoire.

---

## 🛠️ Structure des fichiers clés

| Fichier | Description |
|---------|-------------|
| **`MistralClient.java`** | Gère les appels à l'API Mistral pour générer des histoires. |
| **`DialogScreen.java`** | Écran de dialogue principal où l'utilisateur interagit avec l'histoire générée par l'IA. |
| **`MainGame.java`** | Classe principale qui initialise le jeu et affiche `DialogScreen`. |

---

## 📜 Licence

Ce projet est sous licence **MIT**. Vous êtes libre de l'utiliser, le modifier et le distribuer.

---

## 📬 Contact

Si vous avez des questions ou des suggestions, n'hésitez pas à ouvrir une **issue** ou à me contacter directement !

- **GitHub** : [@data-Twx](https://github.com/data-Twx)

---

## 🌟 Remerciements

- Merci à tous les contributeurs qui aideront à faire grandir ce projet !
- Inspiré par les jeux d'aventure textuels classiques et les avancées en IA générative.

---

## 📝 Notes spécifiques à la branche `windows11-port`

- **Serveur web intégré** : Le serveur est activé par défaut et accessible sur `http://localhost:8080`.
- **Compatibilité** : Cette branche est optimisée pour **Windows 11** et utilise **libGDX** pour le rendu.
- **Tests** : Vérifiez que le serveur répond correctement aux requêtes POST et que l'API Mistral fonctionne avec votre clé.