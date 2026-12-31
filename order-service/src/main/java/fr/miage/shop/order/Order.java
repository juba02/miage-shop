package fr.miage.shop.order;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Order(UUID id, List<OrderLine> lines) {

    public static Order empty() {
        return new Order(UUID.randomUUID(), List.of());
    }

    /** Regroupe les ajouts d'un même produit au même prix sur une seule ligne. */
    public Order withLine(OrderLine added) {
        List<OrderLine> updated = new ArrayList<>(lines);
        for (int i = 0; i < updated.size(); i++) {
            OrderLine line = updated.get(i);
            if (line.productId() == added.productId() && line.unitPrice().compareTo(added.unitPrice()) == 0) {
                updated.set(i, new OrderLine(line.productId(), line.productName(), line.unitPrice(),
                        line.quantity() + added.quantity()));
                return new Order(id, List.copyOf(updated));
            }
        }
        updated.add(added);
        return new Order(id, List.copyOf(updated));
    }

    @JsonProperty
    public BigDecimal total() {
        return lines.stream()
                .map(line -> line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())))
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
    }
}
