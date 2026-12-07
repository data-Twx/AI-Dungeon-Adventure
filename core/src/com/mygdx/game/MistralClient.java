package com.mygdx.game;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class MistralClient {
    private static final String API_URL = "https://api.mistral.ai/v1/chat/completions";
    private static final String MODEL = "mistral-small-latest";
    private static final String SYSTEM_PROMPT =
            "Tu es le maître du donjon d'un jeu d'aventure textuel (AI Dungeon). " +
            "Tu racontes l'histoire à la deuxième personne, de façon immersive et concise. " +
            "Termine chaque réponse en proposant 2 ou 3 choix d'action possibles.";

    private final OkHttpClient client;
    private final MediaType JSON = MediaType.get("application/json");
    private final String apiKey;
    private final List<JSONObject> history = new ArrayList<>();

    public MistralClient() {
        this.apiKey = System.getenv("MISTRAL_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("La variable d'environnement MISTRAL_API_KEY n'est pas définie.");
        }
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
    }

    /**
     * Génère la suite de l'histoire en conservant l'historique de la conversation.
     * @param userInput Le choix/action du joueur.
     * @param maxTokens Nombre maximal de tokens à générer.
     * @return Le texte généré par le modèle.
     */
    public String generateStory(String userInput, int maxTokens) throws IOException {
        history.add(new JSONObject().put("role", "user").put("content", userInput));

        JSONObject body = new JSONObject()
                .put("model", MODEL)
                .put("messages", new JSONArray(history))
                .put("max_tokens", maxTokens)
                .put("temperature", 0.8);

        Request request = new Request.Builder()
                .url(API_URL)
                .post(RequestBody.create(body.toString(), JSON))
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Mistral API : " + response.code() + " - " + responseBody);
            }
            JSONObject json = new JSONObject(responseBody);
            String content = json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content");
            history.add(new JSONObject().put("role", "assistant").put("content", content));
            return content;
        }
    }

    /** Réinitialise l'historique (nouvelle partie). */
    public void resetHistory() {
        history.clear();
        history.add(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
    }
}
