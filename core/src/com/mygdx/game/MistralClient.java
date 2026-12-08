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
 *   - Modèle : variable d'env OLLAMA_MODEL (défaut lfm3)
 *
 * Le paramètre "think": false est envoyé pour empêcher les modèles
 * "reasoning" (lfm3, qwen3...) de remplir le champ "thinking" :
 * la réponse arrive alors directement dans "content", en français.
 */
public class MistralClient {
    private static final String OLLAMA_URL = envOrDefault("OLLAMA_URL", "http://localhost:11434");
    private static final String OLLAMA_MODEL = envOrDefault("OLLAMA_MODEL", "lfm3");

    private static final String SYSTEM_PROMPT =
            "Tu es le maître du donjon d'un jeu d'aventure textuel (AI Dungeon). " +
            "RÈGLE ABSOLUE : réponds UNIQUEMENT en français, jamais en anglais. " +
            "Ne montre aucun raisonnement interne : réponds directement par le texte de l'histoire. " +
            "Raconte l'histoire à la deuxième personne (\"tu\"), de façon immersive et concise (2-4 phrases). " +
            "Termine chaque réponse en proposant 2 ou 3 choix d'action possibles, précédés de tirets.";

    private final OkHttpClient client;
    private final MediaType JSON = MediaType.get("application/json");
    private final List<JSONObject> history = new ArrayList<>();
    private final String backend; // description pour l'UI

    public MistralClient() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS) // génération locale CPU potentiellement lente
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
        this.backend = "Ollama local (" + OLLAMA_URL + ") · modèle : " + OLLAMA_MODEL;
    }

    private static String envOrDefault(String name, String def) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? def : v;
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
            if (!history.isEmpty()) {
                history.remove(history.size() - 1);
            }
            throw e;
        }
    }

    /** Appel Ollama local : POST {OLLAMA_URL}/api/chat (non-streaming, think désactivé). */
    private String generateOllama(int maxTokens) throws IOException {
        JSONObject options = new JSONObject()
                .put("num_predict", maxTokens)
                .put("temperature", 0.8);

        JSONObject body = new JSONObject()
                .put("model", OLLAMA_MODEL)
                .put("messages", new JSONArray(history))
                .put("stream", false)
                .put("think", false) // empêche le remplissage du champ "thinking"
                .put("options", options);

        Request request = new Request.Builder()
                .url(OLLAMA_URL + "/api/chat")
                .post(RequestBody.create(body.toString(), JSON))
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";

            System.out.println("[MistralClient DEBUG] Code HTTP : " + response.code()
                    + " | réponse brute : " + responseBody.length() + " caractères");

            if (!response.isSuccessful()) {
                throw new IOException("Erreur Ollama (" + OLLAMA_URL + ") : " + response.code() + " - " + responseBody);
            }

            JSONObject json = new JSONObject(responseBody);
            if (json.has("error")) {
                throw new IOException("Erreur Ollama : " + json.getString("error")
                        + " (modèle demandé : '" + OLLAMA_MODEL + "' — installez-le via `ollama pull " + OLLAMA_MODEL + "`)");
            }

            if (!json.has("message")) {
                throw new IOException("Réponse Ollama invalide : clé 'message' manquante. Réponse : " + responseBody);
            }
            JSONObject message = json.getJSONObject("message");

            // Extraction : priorité à "content" (rempli grâce à think:false)
            String content = "";
            if (message.has("content") && !message.getString("content").isEmpty()) {
                content = message.getString("content");
            } else if (message.has("response") && !message.getString("response").isEmpty()) {
                content = message.getString("response");
            } else if (message.has("thinking") && !message.getString("thinking").isEmpty()) {
                // Dernier recours si think:false n'est pas supporté par le modèle
                content = message.getString("thinking");
                System.out.println("[MistralClient DEBUG] 'content' vide, fallback sur 'thinking'.");
            } else {
                content = "Désolé, je n'ai pas pu générer de réponse.";
            }

            System.out.println("[MistralClient DEBUG] Contenu extrait : " + content.length() + " caractères. Aperçu : "
                    + (content.length() > 100 ? content.substring(0, 100) + "..." : content));
            return content;
        }
    }

    /** Réinitialise l'historique (nouvelle partie). */
    public void resetHistory() {
        history.clear();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
    }
}
