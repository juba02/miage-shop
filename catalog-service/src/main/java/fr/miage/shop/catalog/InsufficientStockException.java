package fr.miage.shop.catalog;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(Product product, int quantity) {
        super("Stock insuffisant pour " + product.name() + " : " + quantity
                + " demandé(s), " + product.stock() + " disponible(s)");
    }
}
