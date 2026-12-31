package fr.miage.shop.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProductImagesTest {

    @TempDir
    Path volume;

    @Test
    void fillsAnEmptyVolume() throws IOException {
        new ProductImages(volume).copyMissingImages();

        try (Stream<Path> files = Files.list(volume)) {
            assertThat(files.map(file -> file.getFileName().toString()))
                    .containsExactlyInAnyOrder("1.svg", "2.svg", "3.svg", "4.svg");
        }
    }

    @Test
    void keepsAnImageAlreadyOnTheVolume() throws IOException {
        Files.writeString(volume.resolve("1.svg"), "<svg>nouvelle image</svg>");

        new ProductImages(volume).copyMissingImages();

        assertThat(volume.resolve("1.svg")).hasContent("<svg>nouvelle image</svg>");
        assertThat(volume.resolve("2.svg")).exists();
    }

    @Test
    void startsWithoutImagesWhenTheVolumeIsUnusable() throws IOException {
        Path file = Files.createFile(volume.resolve("fichier"));

        ProductImages images = new ProductImages(file);
        images.copyMissingImages();

        assertThat(images.find(1)).isEmpty();
    }
}
