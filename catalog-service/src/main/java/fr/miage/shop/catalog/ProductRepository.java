package fr.miage.shop.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

/** Produits en mémoire. Remplacé par PostgreSQL à l'étape 5. */
@Repository
public class ProductRepository {

    private final List<Product> products = List.of(
            new Product(1, "Sweat Miage", "Sweat à capuche, coton bio", new BigDecimal("34.90"), 25),
            new Product(2, "Gourde inox", "Gourde isotherme 500 ml", new BigDecimal("18.50"), 40),
            new Product(3, "Carnet A5", "Carnet pointillé, 120 pages", new BigDecimal("7.90"), 100),
            new Product(4, "Tote bag", "Sac en toile épaisse", new BigDecimal("12.00"), 0));

    public List<Product> findAll() {
        return products;
    }

    public Optional<Product> findById(long id) {
        return products.stream().filter(product -> product.id() == id).findFirst();
    }
}
