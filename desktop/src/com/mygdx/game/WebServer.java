package com.mygdx.game;

import fi.iki.elonen.NanoHTTPD;
import org.json.JSONObject;
import java.io.IOException;
import java.util.Map;

public class WebServer extends NanoHTTPD {
    private static final int PORT = 8080;
    private MistralClient mistralClient;

    public WebServer() {
        super(PORT);
    }

    public static void startServer() {
        try {
            WebServer server = new WebServer();
            server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false);
            System.out.println("Serveur web démarré sur http://localhost:" + PORT);
        } catch (IOException e) {
            System.err.println("Erreur lors du démarrage du serveur web : " + e.getMessage());
        }
    }

    /**
     * Lance UNIQUEMENT le serveur web, sans ouvrir la fenêtre du jeu :
     * gradlew desktop:runWebServer
     */
    public static void main(String[] args) {
        startServer();
        System.out.println("Appuyez sur Entrée pour arrêter le serveur...");
        try {
            System.in.read();
        } catch (IOException e) {
            // ignore
        }
    }

    private MistralClient getClient() {
        if (mistralClient == null) {
            mistralClient = new MistralClient();
        }
        return mistralClient;
    }

    @Override
    public Response serve(IHTTPSession session) {
        String path = session.getUri();
        Map<String, String> params = session.getParms();

        try {
            if (path.equals("/") && session.getMethod() == Method.GET) {
                return html("<h1>AI Dungeon Adventure - Serveur Web</h1>"
                        + "<p>Endpoints disponibles :</p><ul>"
                        + "<li><code>GET /health</code> : état du serveur</li>"
                        + "<li><code>POST /generate?prompt=...</code> : génère la suite de l'histoire</li>"
                        + "<li><code>POST /reset</code> : nouvelle partie (reset l'historique)</li>"
                        + "</ul>");
            }

            if (path.equals("/health") && session.getMethod() == Method.GET) {
                return json(new JSONObject()
                        .put("status", "ok")
                        .put("backend", getClient().getBackendLabel())
                        .toString());
            }

            if (path.equals("/reset") && session.getMethod() == Method.POST) {
                if (mistralClient != null) mistralClient.resetHistory();
                return json(new JSONObject().put("status", "history reset").toString());
            }

            if (path.equals("/generate")) {
                if (session.getMethod() != Method.POST) {
                    return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, "text/plain", "Utilisez POST.");
                }
                String prompt = params.get("prompt");
                if (prompt == null || prompt.isBlank()) {
                    return newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json",
                            new JSONObject().put("error", "Paramètre 'prompt' manquant.").toString());
                }
                String story = getClient().generateStory(prompt, 300);
                return json(new JSONObject().put("story", story).toString());
            }

            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Page non trouvée.");
        } catch (IllegalStateException e) {
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "application/json",
                    new JSONObject().put("error", e.getMessage()).toString());
        } catch (IOException e) {
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "application/json",
                    new JSONObject().put("error", "Erreur backend Ollama : " + e.getMessage()).toString());
        }
    }

    private Response html(String body) {
        return newFixedLengthResponse(Response.Status.OK, "text/html",
                "<html><body style='font-family:sans-serif;max-width:600px;margin:40px auto'>" + body + "</body></html>");
    }

    private Response json(String body) {
        return newFixedLengthResponse(Response.Status.OK, "application/json", body);
    }
}
