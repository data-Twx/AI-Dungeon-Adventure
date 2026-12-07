package com.mygdx.game;

import fi.iki.elonen.NanoHTTPD;
import java.io.IOException;

public class WebServer extends NanoHTTPD {
    private static final int PORT = 8080;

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
     * Permet de lancer UNIQUEMENT le serveur web, sans ouvrir la fenêtre du jeu :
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

    @Override
    public Response serve(IHTTPSession session) {
        String path = session.getUri();

        if (path.equals("/") && session.getMethod() == Method.GET) {
            return newFixedLengthResponse(
                "<html><body>" +
                "<h1>AI Dungeon Adventure - Serveur Web</h1>" +
                "<p>Utilisez l'API pour générer des histoires :</p>" +
                "<pre>POST /generate?prompt=VOTRE_PROMPT</pre>" +
                "</body></html>"
            );
        } else if (path.equals("/generate") && session.getMethod() == Method.POST) {
            String prompt = session.getParms().get("prompt");
            if (prompt == null || prompt.isEmpty()) {
                return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "Paramètre 'prompt' manquant.");
            }

            try {
                MistralClient client = new MistralClient();
                String story = client.generateStory(prompt, 200);
                return newFixedLengthResponse(
                    "{\"story\": \"" + escapeJson(story) + "\"}"
                );
            } catch (IOException e) {
                return newFixedLengthResponse(
                    Response.Status.INTERNAL_ERROR,
                    "application/json",
                    "{\"error\": \"" + escapeJson(e.getMessage()) + "\"}"
                );
            }
        }

        return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Page non trouvée.");
    }

    private String escapeJson(String input) {
        return input.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r");
    }
}
