package fr.miage.shop.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.springframework.stereotype.Repository;

/** Produits en mémoire. Remplacé par PostgreSQL à l'étape 5. */
@Repository
public class ProductRepository {

    private final Map<Long, Product> products = new TreeMap<>();

    public ProductRepository() {
        save(new Product(1, "Sweat Miage", "Sweat à capuche, coton bio", new BigDecimal("34.90"), 25));
        save(new Product(2, "Gourde inox", "Gourde isotherme 500 ml", new BigDecimal("18.50"), 40));
        save(new Product(3, "Carnet A5", "Carnet pointillé, 120 pages", new BigDecimal("7.90"), 100));
        save(new Product(4, "Tote bag", "Sac en toile épaisse", new BigDecimal("12.00"), 0));
    }

    public synchronized List<Product> findAll() {
        return List.copyOf(products.values());
    }

    public synchronized Optional<Product> findById(long id) {
        return Optional.ofNullable(products.get(id));
    }

    /** Vérifie et retire le stock d'un seul bloc : deux commandes ne peuvent pas prendre le même article. */
    public synchronized Product reserve(long id, int quantity) {
        Product product = findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        if (product.stock() < quantity) {
            throw new InsufficientStockException(product, quantity);
        }
        return save(new Product(product.id(), product.name(), product.description(), product.price(),
                product.stock() - quantity));
    }

    private Product save(Product product) {
        products.put(product.id(), product);
        return product;
    }
}
