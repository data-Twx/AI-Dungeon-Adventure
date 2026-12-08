package com.mygdx.game.utils;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.util.Base64;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

/**
 * Génère des images dynamiques via l'API Google Imagen (Gemini API).
 * La clé est lue dans le fichier api.cfg (propriété GEMINI_API_KEY),
 * recherché à la racine du projet (répertoire de travail, desktop/, ou racine).
 * Fallback sur la variable d'environnement GEMINI_API_KEY si api.cfg est absent.
 *
 * Endpoint utilisé : models/imagen-3.0-generate-002:predict
 * (l'API generateContent de Gemini ne génère pas d'images, Imagen oui).
 */
public class GeminiImageGenerator {

    private static final String IMAGEN_API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/imagen-3.0-generate-002:predict";
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS) // la génération d'image peut être lente
            .build();

    private GeminiImageGenerator() {
    }

    private static String getApiKey() {
        // 1) Fichier api.cfg : on essaie plusieurs emplacements car le répertoire
        //    de travail de l'app desktop peut être le dossier desktop/ ou la racine.
        String[] candidates = {"api.cfg", "../api.cfg", "core/api.cfg", "../core/api.cfg"};
        for (String path : candidates) {
            FileHandle cfg = Gdx.files.local(path);
            if (cfg.exists()) {
                try {
                    Properties props = new Properties();
                    props.load(cfg.read());
                    String key = props.getProperty("GEMINI_API_KEY");
                    if (key != null && !key.isBlank() && !key.contains("ta_cle")) {
                        Gdx.app.log("GeminiImageGenerator", "Clé API lue depuis " + cfg.file().getAbsolutePath());
                        return key.trim();
                    }
                } catch (IOException e) {
                    Gdx.app.error("GeminiImageGenerator", "Impossible de lire " + path, e);
                }
            }
        }
        // 2) Fallback : variable d'environnement
        String key = System.getenv("GEMINI_API_KEY");
        if (key == null || key.isBlank()) {
            Gdx.app.error("GeminiImageGenerator",
                    "Clé API introuvable : créez un fichier api.cfg avec GEMINI_API_KEY=... à la racine du projet (voir api.cfg.example)");
        }
        return key;
    }

    /**
     * Génère une image à partir d'un prompt et la sauvegarde localement.
     *
     * @param prompt     description de la scène (ex: "forêt sombre enchantée, style fantasy 4k")
     * @param outputPath chemin local de sortie (ex: "scenes/foret.png")
     * @return le FileHandle de l'image, ou null en cas d'erreur
     */
    public static FileHandle generateImage(String prompt, String outputPath) {
        String apiKey = getApiKey();
        if (apiKey == null) {
            return null;
        }

        // Échappement des caractères spéciaux du prompt pour le JSON
        String safePrompt = prompt.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
        String jsonBody = "{"
                + "\"instances\":[{\"prompt\":\"" + safePrompt + "\"}],"
                + "\"parameters\":{\"sampleCount\":1,\"aspectRatio\":\"16:9\"}"
                + "}";

        Request request = new Request.Builder()
                .url(IMAGEN_API_URL + "?key=" + apiKey)
                .post(RequestBody.create(jsonBody, JSON))
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                Gdx.app.error("GeminiImageGenerator",
                        "Erreur API Imagen: " + (response.body() != null ? response.body().string() : "pas de corps"));
                return null;
            }

            String base64Image = extractBase64Image(response.body().string());
            if (base64Image == null) {
                Gdx.app.error("GeminiImageGenerator", "Aucune image dans la réponse Imagen.");
                return null;
            }

            byte[] imageBytes = Base64.getDecoder().decode(base64Image);
            FileHandle outputFile = Gdx.files.local(outputPath);
            outputFile.writeBytes(imageBytes, false);

            Gdx.app.log("GeminiImageGenerator", "Image générée et sauvegardée: " + outputPath);
            return outputFile;
        } catch (IOException e) {
            Gdx.app.error("GeminiImageGenerator", "Erreur génération image", e);
            return null;
        }
    }

    /**
     * Extrait le champ bytesBase64Encoded de la réponse :
     * {"predictions":[{"bytesBase64Encoded":"..."}]}
     */
    private static String extractBase64Image(String response) {
        String marker = "\"bytesBase64Encoded\":\"";
        int start = response.indexOf(marker);
        if (start < 0) {
            return null;
        }
        start += marker.length();
        int end = response.indexOf("\"", start);
        if (end < 0) {
            return null;
        }
        return response.substring(start, end);
    }

    /**
     * Retourne l'image en cache si elle existe, sinon la génère.
     */
    public static FileHandle getOrGenerateImage(String prompt, String outputPath) {
        FileHandle cached = Gdx.files.local(outputPath);
        if (cached.exists()) {
            return cached;
        }
        return generateImage(prompt, outputPath);
    }
}
