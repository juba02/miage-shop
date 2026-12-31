package fr.miage.shop.order;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Chaque changement enregistre la commande et son événement dans la même transaction. */
@Service
public class OrderService {

    private final OrderRepository repository;
    private final CatalogClient catalog;
    private final EventOutbox outbox;
    private final TransactionTemplate transaction;

    public OrderService(OrderRepository repository, CatalogClient catalog, EventOutbox outbox,
            TransactionTemplate transaction) {
        this.repository = repository;
        this.catalog = catalog;
        this.outbox = outbox;
        this.transaction = transaction;
    }

    public Order findById(UUID id) {
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Order create() {
        Order order = repository.save(Order.empty());
        outbox.add(OrderEvent.created(order));
        return order;
    }

    /** Réserve d'abord le stock par gRPC : une ligne n'est ajoutée que si le catalogue a accepté. */
    public Order addItem(UUID id, long productId, int quantity) {
        findById(id).requireNotPaid();
        OrderLine line = catalog.reserve(productId, quantity);
        // Transaction ouverte après l'appel réseau, pour ne pas garder un verrou en attendant
        return transaction.execute(status -> {
            Order order = repository.save(lock(id).withLine(line));
            outbox.add(OrderEvent.productAdded(order, line));
            return order;
        });
    }

    @Transactional
    public Order setDeliveryAddress(UUID id, String address) {
        Order order = repository.save(lock(id).withDeliveryAddress(address));
        outbox.add(OrderEvent.deliveryAddressSet(order));
        return order;
    }

    /** Paiement simulé : aucune donnée bancaire n'est demandée. */
    @Transactional
    public Order pay(UUID id) {
        Order order = repository.save(lock(id).pay());
        outbox.add(OrderEvent.paid(order));
        return order;
    }

    private Order lock(UUID id) {
        return repository.findByIdForUpdate(id).orElseThrow(() -> notFound(id));
    }

    private static ResponseStatusException notFound(UUID id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande " + id + " introuvable");
    }
}
