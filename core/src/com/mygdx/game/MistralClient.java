package com.mygdx.game;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Client IA du jeu.
 *
 * Priorité : serveur Ollama LOCAL (gratuit, aucune clé requise)
 *   - URL    : variable d'env OLLAMA_URL   (défaut http://localhost:11434)
 *   - Modèle : variable d'env OLLAMA_MODEL (défaut "mistral" — voir `ollama list`)
 *
 * Fallback : API cloud Mistral si MISTRAL_API_KEY est définie
 *   - Modèle : mistral-small-latest
 */
public class MistralClient {
    private static final String MISTRAL_API_URL = "https://api.mistral.ai/v1/chat/completions";
    private static final String MISTRAL_MODEL = "mistral-small-latest";

    private static final String OLLAMA_URL = envOrDefault("OLLAMA_URL", "http://localhost:11434");
    private static final String OLLAMA_MODEL = envOrDefault("OLLAMA_MODEL", "mistral");

    private static final String SYSTEM_PROMPT =
            "Tu es le maître du donjon d'un jeu d'aventure textuel (AI Dungeon). " +
            "Tu racontes l'histoire à la deuxième personne, de façon immersive et concise. " +
            "Termine chaque réponse en proposant 2 ou 3 choix d'action possibles.";

    private final OkHttpClient client;
    private final MediaType JSON = MediaType.get("application/json");
    private final String mistralApiKey;
    private final List<JSONObject> history = new ArrayList<>();
    private boolean useOllama;

    public MistralClient() {
        this.mistralApiKey = System.getenv("MISTRAL_API_KEY");
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(180, TimeUnit.SECONDS) // génération locale CPU potentiellement lente
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));

        // Sonde le serveur Ollama local ; sinon on exige la clé Mistral
        this.useOllama = pingOllama();
        if (!useOllama && (mistralApiKey == null || mistralApiKey.isEmpty())) {
            throw new IllegalStateException(
                    "Aucun serveur Ollama détecté sur " + OLLAMA_URL +
                    " et MISTRAL_API_KEY non définie. Lancez `ollama serve` ou définissez MISTRAL_API_KEY.");
        }
    }

    private static String envOrDefault(String name, String def) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? def : v;
    }

    /** Vérifie qu'un serveur Ollama répond (GET /api/tags). */
    private boolean pingOllama() {
        try {
            Request request = new Request.Builder()
                    .url(OLLAMA_URL + "/api/tags")
                    .get()
                    .build();
            try (Response response = client.newCall(request).execute()) {
                return response.isSuccessful();
            }
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Génère la suite de l'histoire en conservant l'historique de la conversation.
     * Essaie d'abord Ollama local, puis retombe sur Mistral cloud si la clé est disponible.
     * @param userInput Le choix/action du joueur.
     * @param maxTokens Nombre maximal de tokens à générer.
     * @return Le texte généré par le modèle.
     */
    public String generateStory(String userInput, int maxTokens) throws IOException {
        history.add(new JSONObject().put("role", "user").put("content", userInput));
        try {
            String content;
            if (useOllama) {
                try {
                    content = generateOllama(maxTokens);
                } catch (IOException ollamaError) {
                    if (mistralApiKey == null || mistralApiKey.isEmpty()) {
                        throw ollamaError;
                    }
                    useOllama = false; // fallback cloud
                    content = generateMistral(maxTokens);
                }
            } else {
                content = generateMistral(maxTokens);
            }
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
                .put("model", OLLAMA_MODEL)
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
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Ollama (" + OLLAMA_URL + ") : " + response.code() + " - " + responseBody);
            }
            JSONObject json = new JSONObject(responseBody);
            if (json.has("error")) {
                throw new IOException("Erreur Ollama : " + json.getString("error") +
                        " (modèle '" + OLLAMA_MODEL + "' — vérifiez `ollama list` / la variable OLLAMA_MODEL)");
            }
            return json.getJSONObject("message").getString("content");
        }
    }

    /** Appel API cloud Mistral (fallback). */
    private String generateMistral(int maxTokens) throws IOException {
        JSONObject body = new JSONObject()
                .put("model", MISTRAL_MODEL)
                .put("messages", new JSONArray(history))
                .put("max_tokens", maxTokens)
                .put("temperature", 0.8);

        Request request = new Request.Builder()
                .url(MISTRAL_API_URL)
                .post(RequestBody.create(body.toString(), JSON))
                .addHeader("Authorization", "Bearer " + mistralApiKey)
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Mistral API : " + response.code() + " - " + responseBody);
            }
            JSONObject json = new JSONObject(responseBody);
            return json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content");
        }
    }

    /** Réinitialise l'historique (nouvelle partie). */
    public void resetHistory() {
        history.clear();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
    }
}
