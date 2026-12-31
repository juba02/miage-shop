package fr.miage.shop.order;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** La demande est correcte mais l'état de la commande ne la permet pas. */
public class OrderConflictException extends ResponseStatusException {

    public OrderConflictException(String reason) {
        super(HttpStatus.CONFLICT, reason);
    }
}
