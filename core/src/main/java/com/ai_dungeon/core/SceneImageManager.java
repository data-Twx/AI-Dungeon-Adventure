import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.utils.GdxRuntimeException;

import java.util.Objects;

/**
 * Gère l'affichage et la génération des images de scène.
 */
public class SceneImageManager {
    private Image image;
    private ImageGenerator imageGenerator;

    public SceneImageManager(Image image) {
        this.image = Objects.requireNonNull(image, "L'image ne peut pas être null !");
        this.imageGenerator = new GroqImageClient(); // Par défaut, Groq
    }

    /**
     * Charge et affiche une image de scène générée à partir du prompt.
     * @param sceneDescription Description de la scène à générer.
     */
    public void loadSceneImage(String sceneDescription) {
        try {
            String imageUrl = imageGenerator.generateImage(sceneDescription);
            // Télécharge l'image (simplifié ici, il faut implémenter le téléchargement)
            Texture texture = new Texture(Gdx.files.local("temp_scene.png")); // À remplacer par le téléchargement réel
            image.setDrawable(new TextureRegionDrawable(texture));
        } catch (Exception e) {
            System.err.println("Erreur lors de la génération de l'image : " + e.getMessage());
            // Affiche une image par défaut en cas d'erreur
            try {
                Pixmap defaultPixmap = new Pixmap(Gdx.files.internal("images/default_scene.png"));
                image.setDrawable(new PixmapDrawable(defaultPixmap));
            } catch (GdxRuntimeException ex) {
                System.err.println("Impossible de charger l'image par défaut : " + ex.getMessage());
            }
        }
    }

    /**
     * Change le générateur d'images (ex: passer de Groq à Google).
     * @param generator Le nouveau générateur d'images.
     */
    public void setImageGenerator(ImageGenerator generator) {
        this.imageGenerator = Objects.requireNonNull(generator, "Le générateur ne peut pas être null !");
    }
}