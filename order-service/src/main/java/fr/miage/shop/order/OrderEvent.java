package fr.miage.shop.order;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Champs communs à tous les événements, voir CLAUDE.md. */
public record OrderEvent(UUID eventId, String type, int version, Instant occurredAt, Map<String, Object> payload) {

    public static OrderEvent created(Order order) {
        return of("OrderCreated", Map.of("orderId", order.id()));
    }

    public static OrderEvent productAdded(Order order, OrderLine line) {
        return of("ProductAdded", Map.of("orderId", order.id(), "productId", line.productId(),
                "productName", line.productName(), "quantity", line.quantity()));
    }

    public static OrderEvent deliveryAddressSet(Order order) {
        return of("DeliveryAddressSet", Map.of("orderId", order.id(), "address", order.deliveryAddress()));
    }

    public static OrderEvent paid(Order order) {
        return of("OrderPaid", Map.of("orderId", order.id(), "total", order.total()));
    }

    private static OrderEvent of(String type, Map<String, Object> payload) {
        return new OrderEvent(UUID.randomUUID(), type, 1, Instant.now(), payload);
    }
}
