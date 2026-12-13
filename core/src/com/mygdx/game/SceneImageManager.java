package com.mygdx.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Disposable;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gestion des images de scène :
 * - une image de DÉCOR mise en cache tant que le lieu ne change pas ;
 * - des images d'ACTION (monstre, attaque, fuite...) affichées temporairement ;
 * - retour au décor précédent si le contexte s'y prête, sinon nouveau décor.
 */
public class SceneImageManager implements Disposable {

    public enum ImageType {
        DECOR,
        ACTION
    }

    public interface ImageListener {
        void onImageReady(ImageType type, Texture texture);

        void onImageError(ImageType type, String error);
    }

    private final GrokImageClient grok;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Map<String, Texture> cache = new HashMap<>();
    private final ImageListener listener;

    private Texture currentDecor;
    private String currentDecorKey;
    private Texture currentAction;
    private boolean actionVisible = false;

    public SceneImageManager(ImageListener listener) {
        this.listener = listener;
        this.grok = new GrokImageClient(ApiConfig.get("XAI_API_KEY"));
    }

    /** Appelé quand le MJ décrit un nouveau lieu (forêt, donjon, taverne...). */
    public void onDecorChange(String decorDescription) {
        currentDecorKey = "decor:" + decorDescription.hashCode();
        hideAction();

        Texture cached = cache.get(currentDecorKey);
        if (cached != null) {
            currentDecor = cached;
            listener.onImageReady(ImageType.DECOR, cached);
            return;
        }

        generate(currentDecorKey, ImageType.DECOR,
                "Wide establishing shot of a medieval fantasy RPG location: " + decorDescription
                        + ". Cinematic lighting, atmospheric, no characters, concept-art style, 16:9.",
                1792, 1024);
    }

    /** Appelé pour une action : monstre, attaque, fuite, soin... */
    public void onAction(String actionDescription, String decorContext) {
        String key = "action:" + actionDescription.hashCode();

        Texture cached = cache.get(key);
        if (cached != null) {
            showAction(cached);
            return;
        }

        generate(key, ImageType.ACTION,
                "Dynamic action shot in a medieval fantasy RPG: " + actionDescription
                        + " taking place in: " + decorContext
                        + ". Dramatic lighting, readable silhouette, game concept-art style.",
                1024, 1024);
    }

    /** Revient au décor courant si aucun changement de lieu n'est détecté. */
    public void refreshDecorIfNeeded(String context) {
        if (currentDecorKey == null) {
            onDecorChange(context);
            return;
        }
        hideAction();
    }

    public void hideAction() {
        actionVisible = false;
        if (currentDecor != null) {
            listener.onImageReady(ImageType.DECOR, currentDecor);
        }
    }

    private void showAction(Texture texture) {
        currentAction = texture;
        actionVisible = true;
        listener.onImageReady(ImageType.ACTION, texture);
    }

    /** Texture actuellement affichée : action si visible, sinon décor. */
    public Texture getCurrentTexture() {
        return actionVisible && currentAction != null ? currentAction : currentDecor;
    }

    private void generate(String key, ImageType type, String prompt, int width, int height) {
        pool.submit(() -> {
            try {
                String url = grok.generateImage(prompt, width, height);
                byte[] data;
                try (var in = new URI(url).toURL().openStream()) {
                    data = in.readAllBytes();
                }
                final byte[] imageBytes = data;
                Gdx.app.postRunnable(() -> {
                    try {
                        Pixmap pixmap = new Pixmap(new ByteArrayInputStream(imageBytes), Pixmap.Format.RGBA8888, false);
                        Texture texture = new Texture(pixmap);
                        pixmap.dispose();
                        cache.put(key, texture);
                        if (type == ImageType.DECOR) {
                            currentDecor = texture;
                        } else {
                            showAction(texture);
                        }
                        listener.onImageReady(type, texture);
                    } catch (Exception e) {
                        listener.onImageError(type, e.getMessage());
                    }
                });
            } catch (Exception e) {
                listener.onImageError(type, e.getMessage());
            }
        });
    }

    @Override
    public void dispose() {
        pool.shutdown();
        cache.values().forEach(Texture::dispose);
        cache.clear();
    }
}
