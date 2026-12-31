package fr.miage.shop.order;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Chaque changement enregistre la commande puis prépare l'événement correspondant. */
@Service
public class OrderService {

    private final OrderRepository repository;
    private final CatalogClient catalog;
    private final EventOutbox outbox;

    public OrderService(OrderRepository repository, CatalogClient catalog, EventOutbox outbox) {
        this.repository = repository;
        this.catalog = catalog;
        this.outbox = outbox;
    }

    public Order findById(UUID id) {
        return repository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande " + id + " introuvable"));
    }

    public synchronized Order create() {
        Order order = repository.save(Order.empty());
        outbox.add(OrderEvent.created(order));
        return order;
    }

    /** Réserve d'abord le stock par gRPC : une ligne n'est ajoutée que si le catalogue a accepté. */
    public Order addItem(UUID id, long productId, int quantity) {
        findById(id).requireNotPaid();
        OrderLine line = catalog.reserve(productId, quantity);
        // Verrou pris après l'appel réseau, pour ne pas bloquer les autres commandes
        synchronized (this) {
            Order order = repository.save(findById(id).withLine(line));
            outbox.add(OrderEvent.productAdded(order, line));
            return order;
        }
    }

    public synchronized Order setDeliveryAddress(UUID id, String address) {
        Order order = repository.save(findById(id).withDeliveryAddress(address));
        outbox.add(OrderEvent.deliveryAddressSet(order));
        return order;
    }

    /** Paiement simulé : aucune donnée bancaire n'est demandée. */
    public synchronized Order pay(UUID id) {
        Order order = repository.save(findById(id).pay());
        outbox.add(OrderEvent.paid(order));
        return order;
    }
}
