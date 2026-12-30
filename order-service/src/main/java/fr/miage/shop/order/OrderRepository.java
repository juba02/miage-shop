package fr.miage.shop.order;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Repository;

/** Commandes en mémoire. Remplacé par PostgreSQL à l'étape 5. */
@Repository
public class OrderRepository {

    private final Map<UUID, Order> orders = new ConcurrentHashMap<>();

    public Order create() {
        Order order = Order.empty();
        orders.put(order.id(), order);
        return order;
    }

    public Optional<Order> findById(UUID id) {
        return Optional.ofNullable(orders.get(id));
    }

    public Order addLine(UUID id, OrderLine line) {
        return orders.computeIfPresent(id, (key, order) -> order.withLine(line));
    }
}
