package fr.miage.shop.order;

import java.math.BigDecimal;

/** Le nom et le prix sont copiés du catalogue : ils ne changent plus après la commande. */
public record OrderLine(long productId, String productName, BigDecimal unitPrice, int quantity) {
}
