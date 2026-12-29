package fr.miage.shop.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class ProductNotFoundException extends ResponseStatusException {

    public ProductNotFoundException(long id) {
        super(HttpStatus.NOT_FOUND, "Produit " + id + " introuvable");
    }
}
