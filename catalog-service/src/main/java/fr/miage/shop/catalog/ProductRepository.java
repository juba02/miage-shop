package fr.miage.shop.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ProductRepository {

    private final JdbcClient jdbc;

    public ProductRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Product> findAll() {
        return jdbc.sql("SELECT id, name, description, price, stock FROM product ORDER BY id")
                .query(Product.class).list();
    }

    public Optional<Product> findById(long id) {
        return jdbc.sql("SELECT id, name, description, price, stock FROM product WHERE id = :id")
                .param("id", id).query(Product.class).optional();
    }

    /**
     * Vérifie et retire le stock dans la même requête SQL : deux commandes ne peuvent pas prendre
     * le même article, même avec plusieurs pods du catalogue.
     */
    @Transactional
    public Product reserve(long id, int quantity) {
        int updated = jdbc.sql("UPDATE product SET stock = stock - :quantity WHERE id = :id AND stock >= :quantity")
                .param("id", id).param("quantity", quantity).update();
        Product product = findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        if (updated == 0) {
            throw new InsufficientStockException(product, quantity);
        }
        return product;
    }
}
