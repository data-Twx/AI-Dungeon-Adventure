package com.mygdx.game;

import okhttp3.*;
import org.json.JSONObject;
import java.io.IOException;

public class MistralClient {
    private static final String API_URL = "https://api.mistral.ai/v1/chat/completions";
    private final OkHttpClient client;
    private final MediaType JSON = MediaType.get("application/json");
    private final String apiKey;

    public MistralClient() {
        this.client = new OkHttpClient();
        this.apiKey = System.getenv("MISTRAL_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("La variable d'environnement MISTRAL_API_KEY n'est pas définie.");
        }
    }

    /**
     * Génère une histoire ou une suite d'histoire à partir d'un prompt.
     * @param prompt Le prompt de départ.
     * @param maxTokens Nombre maximal de tokens à générer.
     * @return Le texte généré par le modèle.
     * @throws IOException En cas d'erreur réseau ou API.
     */
    public String generateStory(String prompt, int maxTokens) throws IOException {
        String requestBody = new JSONObject()
                .put("model", "mistral-tiny")
                .put("messages", new JSONObject[]{
                        new JSONObject().put("role", "user").put("content", prompt)
                })
                .put("max_tokens", maxTokens)
                .put("temperature", 0.7)
                .toString();

        Request request = new Request.Builder()
                .url(API_URL)
                .post(RequestBody.create(requestBody, JSON))
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Mistral API : " + response.code() + " - " + response.body().string());
            }
            JSONObject jsonResponse = new JSONObject(response.body().string());
            return jsonResponse.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content");
        }
    }
}