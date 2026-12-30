package fr.miage.shop.delivery;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderEvent(UUID eventId, String type, int version, JsonNode payload) {
}
