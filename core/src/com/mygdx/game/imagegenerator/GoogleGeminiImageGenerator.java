import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import okhttp3.*;

import java.io.IOException;

/**
 * Génère des images via l'API Google Gemini 3.0 Flash.
 */
public class GoogleGeminiImageGenerator implements ImageGenerator {
    private static final String GEMINI_API_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.0-flash:generateContent";
    private static final String GEMINI_API_KEY = System.getenv("GEMINI_API_KEY");

    @Override
    public String generateImage(String prompt) throws IOException {
        if (GEMINI_API_KEY == null || GEMINI_API_KEY.isEmpty()) {
            throw new IOException("GEMINI_API_KEY non définie !");
        }

        OkHttpClient client = new OkHttpClient();

        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("contents", JsonParser.parseString(
            "{\"role\":\"user\",\"parts\":[{\"text\":\"" + prompt + "\"}]}"
        ).getAsJsonObject().toString());

        RequestBody body = RequestBody.create(
            requestBody.toString(),
            MediaType.parse("application/json")
        );

        Request request = new Request.Builder()
            .url(GEMINI_API_URL + "?key=" + GEMINI_API_KEY)
            .post(body)
            .addHeader("Content-Type", "application/json")
            .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Google API : " + response.code() + " - " + response.body().string());
            }

            String responseBody = response.body().string();
            String text = JsonParser.parseString(responseBody)
                .getAsJsonObject()
                .getAsJsonArray("candidates")
                .get(0)
                .getAsJsonObject()
                .getAsJsonObject("content")
                .getAsJsonArray("parts")
                .get(0)
                .getAsJsonObject()
                .get("text")
                .getAsString();

            int startIndex = text.indexOf("![Image](") + 9;
            int endIndex = text.indexOf(")", startIndex);
            return text.substring(startIndex, endIndex);
        }
    }
}