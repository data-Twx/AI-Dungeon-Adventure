package com.mygdx.game.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Base64;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/** Génère une illustration de scène avec l'API OpenAI Images. */
public final class OpenAIImageGenerator {
    private static final String API_URL = "https://api.openai.com/v1/images/generations";
    private static final String MODEL = "gpt-image-2.5-flare";
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build();

    private OpenAIImageGenerator() {
    }

    private static String getApiKey() {
        String[] candidates = {"api.cfg", "../api.cfg", "core/api.cfg", "../core/api.cfg"};
        for (String path : candidates) {
            FileHandle cfg = Gdx.files.local(path);
            if (!cfg.exists()) continue;
            try {
                Properties properties = new Properties();
                properties.load(cfg.read());
                String key = properties.getProperty("OPENAI_API_KEY");
                if (key != null && !key.isBlank() && !key.contains("ta_cle")) {
                    return key.trim();
                }
            } catch (IOException e) {
                Gdx.app.error("OpenAIImageGenerator", "Impossible de lire " + path, e);
            }
        }
        String key = System.getenv("OPENAI_API_KEY");
        if (key == null || key.isBlank()) {
            Gdx.app.error("OpenAIImageGenerator",
                    "Clé API introuvable : ajoutez OPENAI_API_KEY dans api.cfg ou dans l'environnement.");
            return null;
        }
        return key.trim();
    }

    /** Génère l'image et écrit les octets PNG dans le chemin local demandé. */
    public static FileHandle generateImage(String prompt, String outputPath) {
        String apiKey = getApiKey();
        if (apiKey == null) return null;

        JSONObject requestJson = new JSONObject()
                .put("model", MODEL)
                .put("prompt", prompt)
                .put("size", "1536x864")
                .put("quality", "medium")
                .put("output_format", "png");
        Request request = new Request.Builder()
                .url(API_URL)
                .header("Authorization", "Bearer " + apiKey)
                .post(RequestBody.create(requestJson.toString(), JSON))
                .build();

        try (Response response = CLIENT.newCall(request).execute()) {
            String responseText = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                Gdx.app.error("OpenAIImageGenerator",
                        "Erreur API OpenAI (" + response.code() + "): " + responseText);
                return null;
            }

            String base64Image = extractBase64Image(responseText);
            if (base64Image == null) {
                Gdx.app.error("OpenAIImageGenerator", "Aucune image reçue dans la réponse OpenAI.");
                return null;
            }
            FileHandle output = Gdx.files.local(outputPath);
            output.writeBytes(Base64.getDecoder().decode(base64Image), false);
            Gdx.app.log("OpenAIImageGenerator", "Image générée et sauvegardée : " + outputPath);
            return output;
        } catch (IOException | JSONException | IllegalArgumentException e) {
            Gdx.app.error("OpenAIImageGenerator", "Échec de la génération d'image", e);
            return null;
        }
    }

    static String extractBase64Image(String response) throws JSONException {
        JSONObject json = new JSONObject(response);
        JSONArray data = json.optJSONArray("data");
        if (data == null || data.length() == 0) return null;
        String encoded = data.getJSONObject(0).optString("b64_json", null);
        return encoded == null || encoded.isBlank() ? null : encoded;
    }

    public static FileHandle getOrGenerateImage(String prompt, String outputPath) {
        FileHandle cached = Gdx.files.local(outputPath);
        return cached.exists() ? cached : generateImage(prompt, outputPath);
    }
}
