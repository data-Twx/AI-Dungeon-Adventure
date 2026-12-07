package com.mygdx.gamedungeon;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.net.HttpResponse;
import com.badlogic.gdx.net.HttpResponseListener;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

public class AIStoryGenerator {
    private static final String HUGGINGFACE_API_URL = "https://api-inference.huggingface.co/models/gpt2";
    private static final String HUGGINGFACE_API_KEY = "TA_CLEF_API_HUGGINGFACE"; // Remplace par ta clé API Hugging Face

    public interface StoryGenerationCallback {
        void onSuccess(String story);
        void onError(String error);
    }

    public void generateStory(String prompt, final StoryGenerationCallback callback) {
        HttpRequestBuilder requestBuilder = new HttpRequestBuilder();
        Net.HttpRequest httpRequest = requestBuilder
                .newRequest()
                .method(Net.HttpMethods.POST)
                .url(HUGGINGFACE_API_URL)
                .content("{\"inputs\":\"" + prompt + "\",\"parameters\":{\"max_new_tokens\":100,\"temperature\":0.7}}")
                .header("Authorization", "Bearer " + HUGGINGFACE_API_KEY)
                .header("Content-Type", "application/json")
                .build();

        Gdx.net.sendHttpRequest(httpRequest, new HttpResponseListener() {
            @Override
            public void handleHttpResponse(HttpResponse httpResponse) {
                String result = httpResponse.getResultAsString();
                try {
                    JsonValue json = new JsonReader().parse(result);
                    String generatedText = json.get(0).get("generated_text").asString();
                    callback.onSuccess(generatedText);
                } catch (Exception e) {
                    callback.onError("Erreur de parsing : " + e.getMessage());
                }
            }

            @Override
            public void failed(Throwable t) {
                callback.onError("Échec de la requête : " + t.getMessage());
            }

            @Override
            public void cancelled() {
                callback.onError("Requête annulée");
            }
        });
    }
}