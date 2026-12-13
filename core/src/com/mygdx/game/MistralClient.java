package com.mygdx.game;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Client IA du jeu — 100 % LOCAL via Ollama (modèle lfm3-jdr fine-tuné JDR, think désactivé).
 */
public class MistralClient {
    private static final String OLLAMA_URL = envOrDefault("OLLAMA_URL", "http://localhost:11434");
    // Modèle fine-tuné pour le JDR (GGUF importé dans Ollama sous le nom "lfm3-jdr")
    private static final String OLLAMA_MODEL = "lfm3-jdr"; // forcer le modèle

    private static final String SYSTEM_PROMPT =
            "Tu es le maître du donjon d'un jeu d'aventure textuel (AI Dungeon). " +
            "RÈGLE ABSOLUE : réponds UNIQUEMENT en français, jamais en anglais, et ne montre aucun raisonnement interne. " +
            "Raconte l'histoire à la deuxième personne, de façon immersive et concise (150-250 mots). " +
            "Termine chaque réponse par 2 ou 3 choix d'action possibles, chacun sur sa propre ligne et numéroté " +
            "exactement ainsi : 1. ..., 2. ..., 3. ... (le troisième est facultatif). " +
            "Le joueur décide quand utiliser les objets. N'en utilise aucun à sa place. Ajoute à l'inventaire " +
            "les objets réellement collectés et retire seulement ceux qui sont consommés, perdus ou détruits. " +
            "Quand le joueur choisit un objet, résous son usage selon la situation et raconte le résultat. " +
            "Enfin, sur la toute dernière ligne, écris exactement : INVENTAIRE: <liste des objets/sorts/potions " +
            "que possède le héros, séparés par des virgules — ou 'inchangé' s'il n'y a pas de changement>.";

    private final OkHttpClient client;
    private final MediaType JSON = MediaType.get("application/json");
    private final List<JSONObject> history = new ArrayList<>();
    private final String backend;

    public MistralClient() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
        this.backend = "Ollama local (" + OLLAMA_URL + ") · modèle : " + OLLAMA_MODEL;
    }

    private static String envOrDefault(String name, String def) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? def : v;
    }

    public String getBackendLabel() {
        return backend;
    }

    public String generateStory(String userInput, int maxTokens) throws IOException {
        history.add(new JSONObject().put("role", "user").put("content", userInput));
        try {
            String content = generateOllama(maxTokens);
            history.add(new JSONObject().put("role", "assistant").put("content", content));
            return content;
        } catch (IOException e) {
            if (!history.isEmpty()) history.remove(history.size() - 1);
            throw e;
        }
    }

    private String generateOllama(int maxTokens) throws IOException {
        JSONObject options = new JSONObject()
                .put("num_predict", maxTokens)
                .put("temperature", 0.8);

        JSONObject body = new JSONObject()
                .put("model", OLLAMA_MODEL)
                .put("messages", new JSONArray(history))
                .put("stream", false)
                .put("think", false) // désactive le raisonnement interne : réponse directe dans "content"
                .put("options", options);

        Request request = new Request.Builder()
                .url(OLLAMA_URL + "/api/chat")
                .post(RequestBody.create(body.toString(), JSON))
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Ollama (" + OLLAMA_URL + ") : " + response.code() + " - " + responseBody);
            }
            JSONObject json = new JSONObject(responseBody);
            if (json.has("error")) {
                throw new IOException("Erreur Ollama : " + json.getString("error"));
            }
            JSONObject message = json.getJSONObject("message");
            String content;
            if (message.has("content") && !message.getString("content").isEmpty()) {
                content = message.getString("content");
            } else if (message.has("thinking") && !message.getString("thinking").isEmpty()) {
                // filet de sécurité : on nettoie le raisonnement s'il fuite dans "thinking"
                content = stripThinking(message.getString("thinking"));
            } else {
                content = "Désolé, je n'ai pas pu générer de réponse.";
            }
            return content.trim();
        }
    }

    /**
     * Retire un éventuel bloc de raisonnement interne qui aurait fuité dans la réponse.
     */
    private static String stripThinking(String text) {
        String t = text.trim();
        // Coupe tout ce qui précède la première vraie phrase narrative si le texte commence par une méta-analyse
        int nl = t.indexOf('\n');
        if (nl > 0 && nl < 200 && (t.substring(0, nl).contains("utilisateur") || t.substring(0, nl).contains(" dois "))) {
            t = t.substring(nl + 1).trim();
        }
        return t.isEmpty() ? "Désolé, je n'ai pas pu générer de réponse." : t;
    }

    public void resetHistory() {
        history.clear();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
    }
}
