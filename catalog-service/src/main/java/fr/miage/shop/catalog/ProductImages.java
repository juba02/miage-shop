package fr.miage.shop.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/** Images des produits, un fichier {id}.svg par produit. Dans Kubernetes, le dossier est un volume. */
@Component
public class ProductImages {

    private static final Logger log = LoggerFactory.getLogger(ProductImages.class);

    private final Path directory;

    public ProductImages(@Value("${images.dir}") Path directory) {
        this.directory = directory;
    }

    /** Remplit le volume au premier démarrage. Une image déjà présente n'est jamais remplacée. */
    @PostConstruct
    void copyMissingImages() {
        try {
            Files.createDirectories(directory);
            for (Resource image : new PathMatchingResourcePatternResolver().getResources("classpath:images/*.svg")) {
                Path target = directory.resolve(image.getFilename());
                if (Files.notExists(target)) {
                    copy(image, target);
                }
            }
        } catch (IOException e) {
            // La boutique reste utilisable sans images
            log.error("Images impossibles à copier dans {}", directory, e);
        }
    }

    public Optional<Resource> find(long productId) {
        Resource image = new FileSystemResource(directory.resolve(productId + ".svg"));
        return image.isReadable() ? Optional.of(image) : Optional.empty();
    }

    /** Passe par un fichier temporaire : personne ne peut lire une image à moitié copiée. */
    private void copy(Resource image, Path target) throws IOException {
        Path temporary = Files.createTempFile(directory, "copy", ".tmp");
        try (InputStream content = image.getInputStream()) {
            Files.copy(content, temporary, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
