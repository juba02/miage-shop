package fr.miage.shop.order;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    public record AddItemRequest(@NotNull Long productId, @NotNull @Min(1) @Max(100) Integer quantity) {
    }

    public record AddressRequest(@NotBlank @Size(max = 200) String address) {
    }

    @PostMapping
    public ResponseEntity<Order> create() {
        Order order = orders.create();
        return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
    }

    @GetMapping("/{id}")
    public Order findById(@PathVariable UUID id) {
        return orders.findById(id);
    }

    @PostMapping("/{id}/items")
    public Order addItem(@PathVariable UUID id, @Valid @RequestBody AddItemRequest request) {
        return orders.addItem(id, request.productId(), request.quantity());
    }

    @PutMapping("/{id}/address")
    public Order setAddress(@PathVariable UUID id, @Valid @RequestBody AddressRequest request) {
        return orders.setDeliveryAddress(id, request.address().strip());
    }

    @PostMapping("/{id}/payment")
    public Order pay(@PathVariable UUID id) {
        return orders.pay(id);
    }
}
