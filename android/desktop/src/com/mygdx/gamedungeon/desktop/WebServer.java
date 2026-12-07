package com.mygdx.gamedungeon.desktop;

import com.mygdx.gamedungeon.AIStoryGenerator;
import fi.iki.elonen.NanoHTTPD;
import com.google.gson.Gson;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Serveur web intégré utilisant NanoHTTPD pour exposer une API locale
 * permettant de générer des histoires via un navigateur ou une requête HTTP.
 */
public class WebServer extends NanoHTTPD {

    private final AIStoryGenerator storyGenerator;
    private final Gson gson;
    private boolean isRunning = false;

    public WebServer(int port, AIStoryGenerator storyGenerator) {
        super(port);
        this.storyGenerator = storyGenerator;
        this.gson = new Gson();
    }

    @Override
    public Response serve(IHTTPSession session) {
        String path = session.getUri();
        Map<String, String> response = new HashMap<>();

        if ("POST".equalsIgnoreCase(session.getMethod().toString()) && "/generate".equals(path)) {
            try {
                // Lire les paramètres de la requête
                Map<String, String> files = new HashMap<>();
                session.parseBody(files);
                String postData = files.get("postData");
                
                // Extraire le prompt de la requête
                String prompt = session.getParms().get("prompt");
                if (prompt == null || prompt.isEmpty()) {
                    response.put("error", "Le paramètre 'prompt' est requis.");
                    return newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", gson.toJson(response));
                }

                // Générer l'histoire
                String story = storyGenerator.generateStory(prompt);
                response.put("story", story);
                return newFixedLengthResponse(Response.Status.OK, "application/json", gson.toJson(response));
            } catch (IOException | ResponseException e) {
                response.put("error", "Erreur lors de la génération de l'histoire : " + e.getMessage());
                return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "application/json", gson.toJson(response));
            }
        } else if ("".equals(path) || "/".equals(path)) {
            // Page d'accueil simple
            String html = "<html><body style='font-family: Arial, sans-serif; text-align: center; padding: 50px;'>"
                    + "<h1>AI Dungeon Adventure - Serveur Web</h1>"
                    + "<p>Bienvenue ! Ce serveur permet de générer des histoires via une API locale.</p>"
                    + "<h3>Exemple d'utilisation :</h3>"
                    + "<pre>POST http://localhost:8080/generate?prompt=Votre+prompt+ici</pre>"
                    + "<p>Réponse attendue : {\"story\": \"...\"}</p>"
                    + "</body></html>";
            return newFixedLengthResponse(html);
        } else {
            response.put("error", "Chemin non trouvé.");
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "application/json", gson.toJson(response));
        }
    }

    /**
     * Démarre le serveur web.
     * @return true si le serveur a démarré avec succès, false sinon.
     */
    public boolean startServer() {
        try {
            start(NanoHTTPD.SOCKET_READ_TIMEOUT, false);
            isRunning = true;
            System.out.println("Serveur web démarré sur http://localhost:8080");
            return true;
        } catch (IOException e) {
            System.err.println("Erreur lors du démarrage du serveur web : " + e.getMessage());
            isRunning = false;
            return false;
        }
    }

    /**
     * Arrête le serveur web.
     */
    public void stopServer() {
        try {
            stop();
            isRunning = false;
            System.out.println("Serveur web arrêté.");
        } catch (InterruptedException e) {
            System.err.println("Erreur lors de l'arrêt du serveur web : " + e.getMessage());
        }
    }

    /**
     * Vérifie si le serveur est en cours d'exécution.
     * @return true si le serveur est actif, false sinon.
     */
    public boolean isRunning() {
        return isRunning;
    }
}