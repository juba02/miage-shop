package fr.miage.shop.order;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Order(UUID id, List<OrderLine> lines, String deliveryAddress, boolean paid) {

    public static Order empty() {
        return new Order(UUID.randomUUID(), List.of(), null, false);
    }

    /** Regroupe les ajouts d'un même produit au même prix sur une seule ligne. */
    public Order withLine(OrderLine added) {
        requireNotPaid();
        List<OrderLine> updated = new ArrayList<>(lines);
        for (int i = 0; i < updated.size(); i++) {
            OrderLine line = updated.get(i);
            if (line.productId() == added.productId() && line.unitPrice().compareTo(added.unitPrice()) == 0) {
                updated.set(i, new OrderLine(line.productId(), line.productName(), line.unitPrice(),
                        line.quantity() + added.quantity()));
                return new Order(id, List.copyOf(updated), deliveryAddress, paid);
            }
        }
        updated.add(added);
        return new Order(id, List.copyOf(updated), deliveryAddress, paid);
    }

    public Order withDeliveryAddress(String address) {
        requireNotPaid();
        return new Order(id, lines, address, paid);
    }

    public Order pay() {
        requireNotPaid();
        if (lines.isEmpty()) {
            throw new OrderConflictException("La commande est vide");
        }
        if (deliveryAddress == null) {
            throw new OrderConflictException("Il manque l'adresse de livraison");
        }
        return new Order(id, lines, deliveryAddress, true);
    }

    public void requireNotPaid() {
        if (paid) {
            throw new OrderConflictException("La commande est déjà payée");
        }
    }

    @JsonProperty
    public BigDecimal total() {
        return lines.stream()
                .map(line -> line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())))
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
    }
}
