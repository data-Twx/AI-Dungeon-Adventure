import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;

import java.io.IOException;
import java.util.Objects;

/**
 * Gère l'affichage des images de scène en utilisant un générateur d'images.
 */
public class SceneImageManager {
    private final Image image;
    private ImageGenerator imageGenerator;

    public SceneImageManager(Image image) {
        this.image = image;
        // Initialise le générateur d'images (par défaut : Groq)
        this.imageGenerator = new GroqImageClient();
    }

    /**
     * Charge une image de scène en utilisant le générateur d'images configuré.
     * @param sceneDescription Description textuelle de la scène.
     */
    public void loadSceneImage(String sceneDescription) {
        try {
            // Génère l'image via l'API configurée
            String imageUrl = imageGenerator.generateImage(sceneDescription);

            // Télécharge l'image depuis l'URL
            Pixmap pixmap = new Pixmap(new FileHandle(imageUrl));
            image.setDrawable(new PixmapDrawable(pixmap));
            image.setVisible(true);
        } catch (IOException e) {
            System.err.println("Erreur génération image : " + e.getMessage());
            // Affiche une image par défaut en cas d'erreur
            Pixmap defaultPixmap = new Pixmap(Gdx.files.internal("images/default_scene.png"));
            image.setDrawable(new PixmapDrawable(defaultPixmap));
        }
    }

    /**
     * Change le générateur d'images (ex: passer de Groq à Google).
     * @param generator Le nouveau générateur d'images.
     */
    public void setImageGenerator(ImageGenerator generator) {
        this.imageGenerator = Objects.requireNonNull(generator, "Le générateur ne peut pas être null !");
    }
<<<<<<< Updated upstream
}
=======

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
                        Pixmap pixmap = new Pixmap(imageBytes, 0, imageBytes.length);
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
>>>>>>> Stashed changes
