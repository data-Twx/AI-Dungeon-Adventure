package com.mygdx.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.mygdx.game.utils.GeminiImageGenerator;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gère la génération et l'affichage asynchrones d'une image de scène.
 */
public class SceneImageManager implements AutoCloseable {
    private final Image image;
    private final ExecutorService imageWorker = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "scene-image-generator");
        thread.setDaemon(true);
        return thread;
    });
    private volatile boolean disposed;
    private Texture texture;

    public SceneImageManager(Image image) {
        this.image = image;
    }

    public void loadSceneImage(String sceneDescription) {
        if (sceneDescription == null || sceneDescription.isBlank()) {
            return;
        }

        String outputPath = "scenes/scene_" + Integer.toUnsignedString(sceneDescription.hashCode()) + ".png";
        imageWorker.submit(() -> {
            FileHandle file;
            try {
                file = GeminiImageGenerator.getOrGenerateImage(sceneDescription, outputPath);
            } catch (RuntimeException e) {
                Gdx.app.error("SceneImageManager", "Erreur pendant la génération de l'image.", e);
                return;
            }
            if (file == null) {
                Gdx.app.error("SceneImageManager", "Impossible de générer l'image de la scène.");
                return;
            }

            Gdx.app.postRunnable(() -> {
                if (disposed) {
                    return;
                }
                try {
                    Texture nextTexture = new Texture(file);
                    if (texture != null) {
                        texture.dispose();
                    }
                    texture = nextTexture;
                    image.setDrawable(new TextureRegionDrawable(texture));
                    image.setVisible(true);
                } catch (RuntimeException e) {
                    Gdx.app.error("SceneImageManager", "Impossible d'afficher l'image générée.", e);
                }
            });
        });
    }

    @Override
    public void close() {
        disposed = true;
        imageWorker.shutdownNow();
        if (texture != null) {
            texture.dispose();
            texture = null;
        }
    }
}
