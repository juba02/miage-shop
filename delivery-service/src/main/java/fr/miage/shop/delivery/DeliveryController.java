package fr.miage.shop.delivery;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/deliveries")
public class DeliveryController {

    private final DeliveryRepository repository;

    public DeliveryController(DeliveryRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/{orderId}")
    public Delivery findByOrderId(@PathVariable UUID orderId) {
        return repository.findByOrderId(orderId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Aucune livraison pour la commande " + orderId));
    }
}
