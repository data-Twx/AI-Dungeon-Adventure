package com.mygdx.game;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONObject;

import java.io.IOException;

/**
 * Client minimal pour l'API xAI (Grok) : génération d'images de scènes JDR.
 * Endpoint compatible OpenAI : POST https://api.x.ai/v1/images/generations
 */
public class GrokImageClient {

    private static final String XAI_IMAGES_URL = "https://api.x.ai/v1/images/generations";
    private static final String DEFAULT_MODEL = "grok-imagine-image";

    private final OkHttpClient client = new OkHttpClient();
    private final String apiKey;
    private final String model;

    public GrokImageClient(String apiKey) {
        this(apiKey, DEFAULT_MODEL);
    }

    public GrokImageClient(String apiKey, String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    /**
     * Génère une image et retourne son URL de téléchargement.
     */
    public String generateImage(String prompt, int width, int height) throws IOException {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IOException("Clé XAI_API_KEY manquante (api.cfg ou variable d'environnement).");
        }

        JSONObject body = new JSONObject()
                .put("model", model)
                .put("prompt", prompt)
                .put("n", 1)
                .put("size", width + "x" + height);

        Request request = new Request.Builder()
                .url(XAI_IMAGES_URL)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                .build();

        try (Response response = client.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("Erreur xAI (" + response.code() + ") : " + responseBody);
            }
            return new JSONObject(responseBody)
                    .getJSONArray("data")
                    .getJSONObject(0)
                    .getString("url");
        }
    }
}
