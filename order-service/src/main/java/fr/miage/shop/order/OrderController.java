package fr.miage.shop.order;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderRepository repository;
    private final CatalogClient catalog;

    public OrderController(OrderRepository repository, CatalogClient catalog) {
        this.repository = repository;
        this.catalog = catalog;
    }

    public record AddItemRequest(@NotNull Long productId, @NotNull @Min(1) @Max(100) Integer quantity) {
    }

    @PostMapping
    public ResponseEntity<Order> create() {
        Order order = repository.create();
        return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
    }

    @GetMapping("/{id}")
    public Order findById(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande " + id + " introuvable"));
    }

    /** Réserve d'abord le stock par gRPC : une ligne n'est ajoutée que si le catalogue a accepté. */
    @PostMapping("/{id}/items")
    public Order addItem(@PathVariable UUID id, @Valid @RequestBody AddItemRequest request) {
        findById(id);
        OrderLine line = catalog.reserve(request.productId(), request.quantity());
        return repository.addLine(id, line);
    }
}
