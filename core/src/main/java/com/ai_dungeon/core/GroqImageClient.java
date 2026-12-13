import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import okhttp3.*;

import java.io.IOException;

/**
 * Génère des images via l'API Groq (Llama 3.2 Vision).
 */
public class GroqImageClient implements ImageGenerator {
    private static final String GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String GROQ_API_KEY = System.getenv("GROQ_API_KEY");

    @Override
    public String generateImage(String prompt) throws IOException {
        if (GROQ_API_KEY == null || GROQ_API_KEY.isEmpty()) {
            throw new IOException("GROQ_API_KEY non définie !");
        }

        OkHttpClient client = new OkHttpClient();

        JsonObject message = new JsonObject();
        message.addProperty("role", "user");
        message.addProperty("content", prompt);

        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", "llama3-2-vision-11b");
        requestBody.add("messages", new Gson().toJsonTree(new java.util.ArrayList<JsonObject>() {{ add(message); }}));

        RequestBody body = RequestBody.create(
            requestBody.toString(),
            MediaType.parse("application/json")
        );

        Request request = new Request.Builder()
            .url(GROQ_API_URL)
            .post(body)
            .addHeader("Authorization", "Bearer " + GROQ_API_KEY)
            .addHeader("Content-Type", "application/json")
            .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Erreur Groq API : " + response.code() + " - " + response.body().string());
            }
            String responseBody = response.body().string();
            return JsonParser.parseString(responseBody)
                .getAsJsonObject()
                .getAsJsonArray("choices")
                .get(0)
                .getAsJsonObject()
                .get("message")
                .getAsJsonObject()
                .get("content")
                .getAsString();
        }
    }
}