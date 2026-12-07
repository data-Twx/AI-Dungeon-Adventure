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
- **Python 3.10+** (optionnel) : Si tu utilises une API externe pour l'IA (ex. : Hugging Face, OpenAI).
- **Android Studio** (pour la version Android).
- **Librairies** :
  - `libGDX` : Pour le développement du jeu.
  - `OkHttp` ou `Retrofit` : Pour les appels API si tu utilises une IA externe.
  - `Gson` ou `Jackson` : Pour la gestion des données JSON.
  - `NanoHTTPD` : Pour le serveur web intégré (déjà inclus dans le projet).

---

### Cloner le dépôt
```bash
git clone https://github.com/data-Twx/AI-Dungeon-Adventure.git
cd AI-Dungeon-Adventure
```

---

### Configuration du projet (Windows 11)
1. **Créer un fichier `local.properties`** dans le dossier racine :
   ```properties
   # Clé API pour l'IA (si applicable)
   AI_API_KEY=ta_clef_api_ici
   ```
2. **Compiler le projet** :
   ```bash
   ./gradlew desktop:build
   ```

---

### Lancer le jeu (Windows 11)
1. Ouvrez le projet dans **Android Studio**.
2. Sélectionnez le module **`desktop`** dans la configuration de lancement.
3. Lancez l'application.
4. Le **serveur web intégré** démarre automatiquement sur le port `8080`.
5. Accédez à l'interface via un navigateur : **`http://localhost:8080`**.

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

#### Avec JavaScript (Fetch API)
```javascript
fetch('http://localhost:8080/generate?prompt=Écris une histoire courte.', {
  method: 'POST'
})
.then(response => response.json())
.then(data => console.log(data.story));
```

---

## 🛠️ Structure du projet (Windows 11)

```bash
AI-Dungeon-Adventure/
├── android/                  # Code spécifique à Android
│   ├── src/
│   └── build.gradle
├── core/                     # Code commun (moteur de jeu, logique)
│   ├── src/
│   └── build.gradle
├── desktop/                  # Code spécifique à Windows 11 (serveur web intégré)
│   ├── src/
│   └── build.gradle
├── backend/                  # Backend (si applicable)
│   ├── src/
│   └── pom.xml
├── assets/                   # Ressources (images, sons, polices)
├── docs/                     # Documentation
├── scripts/                  # Scripts utiles (ex. : génération de quêtes)
├── README.md                 # Ce fichier
└── .gitignore                # Fichiers à ignorer
```

---

## 🤖 IA et Génération d'histoire

### Options pour l'IA
1. **Modèle local** :
   - Utiliser un modèle léger comme **TinyLlama** ou **Mistral-7B** avec **Hugging Face Transformers**.
   - Exemple de code pour charger un modèle :
     ```python
     from transformers import AutoModelForCausalLM, AutoTokenizer

     model_name = "TinyLlama/TinyLlama-1.1B"
     tokenizer = AutoTokenizer.from_pretrained(model_name)
     model = AutoModelForCausalLM.from_pretrained(model_name)
     ```

2. **API externe** :
   - Utiliser des services comme **OpenAI**, **Hugging Face Inference API** ou **Replicate**.
   - Exemple d'appel API :
     ```java
     OkHttpClient client = new OkHttpClient();
     String json = "{\"prompt\": \"Écris une histoire courte sur un aventurier dans une forêt enchantée.\", \"max_tokens\": 100}";
     Request request = new Request.Builder()
         .url("https://api.openai.com/v1/completions")
         .post(RequestBody.create(json, MediaType.get("application/json")))
         .addHeader("Authorization", "Bearer " + System.getenv("AI_API_KEY"))
         .build();
     ```

---

## 📂 Contribution

Les contributions sont les bienvenues ! Voici comment participer :

1. **Fork le projet** et créez une branche pour votre contribution.
2. **Ajoutez vos fonctionnalités** ou corrigez des bugs.
3. **Soumettez une Pull Request** avec une description claire de vos changements.

### Règles de contribution
- Respectez le **code de conduite**.
- Testez vos modifications avant de soumettre une PR.
- Documentez vos changements dans le code et le `README.md` si nécessaire.

---

## 📜 Licence

Ce projet est sous licence **MIT**. Vous êtes libre de l'utiliser, le modifier et le distribuer.

---

## 📬 Contact

Si vous avez des questions ou des suggestions, n'hésitez pas à ouvrir une **issue** ou à me contacter directement !

- **GitHub** : [@data-Twx](https://github.com/data-Twx)
- **Email** : ton.email@example.com (à remplacer)

---

## 🌟 Remerciements

- Merci à tous les contributeurs qui aideront à faire grandir ce projet !
- Inspiré par les jeux d'aventure textuels classiques et les avancées en IA générative.

---

## 📝 Notes spécifiques à la branche `windows11-port`

- **Serveur web intégré** : Le serveur est activé par défaut et accessible sur `http://localhost:8080`.
- **Compatibilité** : Cette branche est optimisée pour **Windows 11** et utilise **libGDX** pour le rendu.
- **Tests** : Vérifiez que le serveur répond correctement aux requêtes POST avant de fusionner avec `main`.
