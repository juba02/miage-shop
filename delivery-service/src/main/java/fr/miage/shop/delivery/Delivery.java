package fr.miage.shop.delivery;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Ce que la livraison sait d'une commande, reconstruit à partir des événements. */
public record Delivery(UUID orderId, Map<String, Integer> items, String address, Status status) {

    public enum Status {
        /** Commande pas encore payée */
        WAITING_PAYMENT,
        /** Commande payée, colis à préparer */
        PREPARING
    }

    public static Delivery waiting(UUID orderId) {
        return new Delivery(orderId, Map.of(), null, Status.WAITING_PAYMENT);
    }

    public Delivery withItem(String productName, int quantity) {
        Map<String, Integer> updated = new TreeMap<>(items);
        updated.merge(productName, quantity, Integer::sum);
        return new Delivery(orderId, updated, address, status);
    }

    public Delivery withAddress(String newAddress) {
        return new Delivery(orderId, items, newAddress, status);
    }

    public Delivery paid() {
        return new Delivery(orderId, items, address, Status.PREPARING);
    }
}
