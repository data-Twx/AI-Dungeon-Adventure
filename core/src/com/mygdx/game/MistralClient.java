package com.mygdx.game;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Client IA du jeu — 100 % LOCAL via Ollama.
 *
 *   - URL    : variable d'env OLLAMA_URL   (défaut http://localhost:11434)
 *   - Modèle : variable d'env OLLAMA_MODEL ; si non définie, le PREMIER modèle
 *              disponible sur le serveur (GET /api/tags) est utilisé automatiquement.
 *
 * Plus de fallback cloud : si Ollama ne répond pas ou si le modèle est introuvable,
 * une erreur explicite est levée (plus de 402 Mistral silencieux).
 */
public class MistralClient {
    private static final String OLLAMA_URL = envOrDefault("OLLAMA_URL", "http://localhost:11434");

    private static final String SYSTEM_PROMPT =
            "Tu es le maître du donjon d'un jeu d'aventure textuel (AI Dungeon). " +
            "Tu racontes l'histoire à la deuxième personne, de façon immersive et concise. " +
            "Termine chaque réponse en proposant 2 ou 3 choix d'action possibles.";

    private final OkHttpClient client;
    private final MediaType JSON = MediaType.get("application/json");
    private final List<JSONObject> history = new ArrayList<>();
    private final String model;   // modèle Ollama réellement utilisé
    private final String backend; // description pour l'UI, ex. "Ollama local · lfm3:latest"

    public MistralClient() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS) // génération locale CPU potentiellement lente
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));

        String configured = System.getenv("OLLAMA_MODEL");
        if (configured != null && !configured.isEmpty()) {
            this.model = configured;
        } else {
            // Auto-détection : premier modèle disponible sur le serveur
            this.model = detectFirstModel();
        }
        this.backend = "Ollama local (" + OLLAMA_URL + ") · modèle : " + model;
    }

    private static String envOrDefault(String name, String def) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? def : v;
    }

    /** GET /api/tags → renvoie le nom du premier modèle installé, ou lève une erreur claire. */
    private String detectFirstModel() {
        Request request = new Request.Builder()
                .url(OLLAMA_URL + "/api/tags")
                .get()
                .build();
        try (Response response = client.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IllegalStateException("Ollama répond mais avec une erreur " + response.code() + " : " + body);
            }
            JSONArray models = new JSONObject(body).getJSONArray("models");
            if (models.length() == 0) {
                throw new IllegalStateException(
                        "Aucun modèle installé sur Ollama (" + OLLAMA_URL + "). " +
                        "Téléchargez-en un avec : ollama pull qwen3.5:4b");
            }
            return models.getJSONObject(0).getString("name");
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Impossible de contacter Ollama sur " + OLLAMA_URL + " (" + e.getMessage() + "). " +
                    "Vérifiez que le serveur tourne (`ollama serve`) et que OLLAMA_URL est correct.", e);
        }
    }

    /** Nom du backend actif (pour affichage dans l'UI). */
    public String getBackendLabel() {
        return backend;
    }

    /**
     * Génère la suite de l'histoire en conservant l'historique de la conversation.
     * @param userInput Le choix/action du joueur.
     * @param maxTokens Nombre maximal de tokens à générer.
     * @return Le texte généré par le modèle local.
     */
    public String generateStory(String userInput, int maxTokens) throws IOException {
        history.add(new JSONObject().put("role", "user").put("content", userInput));
        try {
            String content = generateOllama(maxTokens);
            history.add(new JSONObject().put("role", "assistant").put("content", content));
            return content;
        } catch (IOException e) {
            // Retire le message utilisateur en cas d'échec pour éviter les doublons au réessai
            if (!history.isEmpty()) {
                history.remove(history.size() - 1);
            }
            throw e;
        }
    }

    /** Appel Ollama local : POST {OLLAMA_URL}/api/chat (non-streaming). */
    private String generateOllama(int maxTokens) throws IOException {
        JSONObject options = new JSONObject()
                .put("num_predict", maxTokens)
                .put("temperature", 0.8);

        JSONObject body = new JSONObject()
                .put("model", model)
                .put("messages", new JSONArray(history))
                .put("stream", false)
                .put("options", options);

        Request request = new Request.Builder()
                .url(OLLAMA_URL + "/api/chat")
                .post(RequestBody.create(body.toString(), JSON))
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";
            System.out.println("[MistralClient] Réponse brute Ollama (" + response.code() + ", "
                    + responseBody.length() + " caractères) : "
                    + responseBody.substring(0, Math.min(300, responseBody.length())));
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Ollama (" + OLLAMA_URL + ") : " + response.code() + " - " + responseBody);
            }
            JSONObject json = new JSONObject(responseBody);
            if (json.has("error")) {
                throw new IOException("Erreur Ollama : " + json.getString("error") +
                        " (modèle demandé : '" + model + "' — liste des modèles : `ollama list`, " +
                        "ou définissez OLLAMA_MODEL)");
            }
            String content = json.getJSONObject("message").getString("content");
            System.out.println("[MistralClient] content extrait : " + content.length() + " caractères.");
            return content;
        }
    }

    /** Réinitialise l'historique (nouvelle partie). */
    public void resetHistory() {
        history.clear();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
    }
}
