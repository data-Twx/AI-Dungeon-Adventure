package com.mygdx.game;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MistralClientHistoryTest {

    @Test
    public void restoresOnlyConversationMessagesAndKeepsCurrentSystemPrompt() {
        JSONArray savedHistory = new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", "outdated prompt"))
                .put(new JSONObject().put("role", "user").put("content", "Je pars vers le nord."))
                .put(new JSONObject().put("role", "assistant").put("content", "La forêt s'assombrit."));

        MistralClient client = new MistralClient();
        client.restoreHistory(savedHistory);

        JSONArray restored = client.exportHistory();
        assertEquals(3, restored.length());
        assertEquals("system", restored.getJSONObject(0).getString("role"));
        assertEquals("Je pars vers le nord.", restored.getJSONObject(1).getString("content"));
        assertEquals("La forêt s'assombrit.", restored.getJSONObject(2).getString("content"));
    }

    @Test
    public void ignoresInvalidEntriesWhenRestoringHistory() {
        JSONArray savedHistory = new JSONArray()
                .put("invalid entry")
                .put(new JSONObject().put("role", "tool").put("content", "ignored"))
                .put(new JSONObject().put("role", "user").put("content", ""));

        MistralClient client = new MistralClient();
        client.restoreHistory(savedHistory);

        JSONArray restored = client.exportHistory();
        assertEquals(1, restored.length());
        assertEquals("system", restored.getJSONObject(0).getString("role"));
    }
}
