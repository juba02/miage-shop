package fr.miage.shop.catalog;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private static final MediaType SVG = MediaType.valueOf("image/svg+xml");

    private final ProductRepository repository;
    private final ProductImages images;

    public ProductController(ProductRepository repository, ProductImages images) {
        this.repository = repository;
        this.images = images;
    }

    @GetMapping
    public List<Product> findAll() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Product findById(@PathVariable long id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<Resource> findImage(@PathVariable long id) throws IOException {
        Resource image = images.find(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Pas d'image pour le produit " + id));
        return ResponseEntity.ok()
                .contentType(SVG)
                .lastModified(image.lastModified())
                // Le navigateur garde l'image mais vérifie qu'elle n'a pas changé
                .cacheControl(CacheControl.noCache())
                // Un SVG peut contenir du code : interdit de l'exécuter
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
                .body(image);
    }
}
