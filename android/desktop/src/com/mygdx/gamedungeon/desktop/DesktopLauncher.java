package com.mygdx.gamedungeon.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.mygdx.gamedungeon.AIStoryGenerator;
import com.mygdx.gamedungeon.MainGame;

public class DesktopLauncher {
    public static void main(String[] arg) {
        // Initialiser le générateur d'histoires
        AIStoryGenerator storyGenerator = new AIStoryGenerator();

        // Démarrer le serveur web
        WebServer webServer = new WebServer(8080, storyGenerator);
        if (webServer.startServer()) {
            System.out.println("Serveur web actif sur http://localhost:8080");
        }

        // Configuration de l'application libGDX
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("AI Dungeon Adventure - Windows");
        config.setWindowedMode(1024, 768);
        config.setResizable(true);

        // Lancer l'application principale
        new Lwjgl3Application(new MainGame(), config);

        // Arrêter le serveur web à la fermeture de l'application
        Runtime.getRuntime().addShutdownHook(new Thread(webServer::stopServer));
    }
}