package fr.miage.shop.delivery;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Repository;

/** Livraisons en mémoire. Remplacé par PostgreSQL à l'étape 5. */
@Repository
public class DeliveryRepository {

    private final Map<UUID, Delivery> deliveries = new HashMap<>();
    private final Set<UUID> handledEvents = new HashSet<>();

    public synchronized Optional<Delivery> findByOrderId(UUID orderId) {
        return Optional.ofNullable(deliveries.get(orderId));
    }

    /** Un événement reçu deux fois n'est compté qu'une fois. */
    public synchronized void apply(OrderEvent event) {
        if (handledEvents.contains(event.eventId())) {
            return;
        }
        UUID orderId = UUID.fromString(event.payload().required("orderId").asText());
        Delivery delivery = deliveries.getOrDefault(orderId, Delivery.waiting(orderId));
        deliveries.put(orderId, switch (event.type()) {
            case "OrderCreated" -> delivery;
            case "ProductAdded" -> delivery.withItem(event.payload().required("productName").asText(),
                    event.payload().required("quantity").asInt());
            case "DeliveryAddressSet" -> delivery.withAddress(event.payload().required("address").asText());
            case "OrderPaid" -> delivery.paid();
            default -> throw new IllegalArgumentException("Type d'événement inconnu : " + event.type());
        });
        handledEvents.add(event.eventId());
    }
}
