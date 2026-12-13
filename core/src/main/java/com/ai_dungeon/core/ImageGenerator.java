/**
 * Interface pour générer des images via différentes APIs.
 */
public interface ImageGenerator {
    String generateImage(String prompt) throws Exception;
}