package fr.miage.shop.order;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * File d'attente entre les commandes et Redis. Si Redis est arrêté, les commandes continuent
 * et les événements partent dans l'ordre à son retour. Table PostgreSQL à l'étape 5.
 */
@Component
public class EventOutbox {

    private static final Logger log = LoggerFactory.getLogger(EventOutbox.class);

    private final Queue<String> pending = new ConcurrentLinkedQueue<>();
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final String key;

    public EventOutbox(StringRedisTemplate redis, ObjectMapper json, @Value("${events.key}") String key) {
        this.redis = redis;
        this.json = json;
        this.key = key;
    }

    public void add(OrderEvent event) {
        try {
            pending.add(json.writeValueAsString(event));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Événement impossible à écrire en JSON", e);
        }
    }

    /** Un événement n'est retiré de la file qu'une fois accepté par Redis. */
    @Scheduled(fixedDelay = 500)
    void publish() {
        try {
            for (String event = pending.peek(); event != null; event = pending.peek()) {
                redis.opsForList().rightPush(key, event);
                pending.remove();
            }
        } catch (DataAccessException e) {
            log.warn("Redis injoignable, {} événement(s) en attente", pending.size());
        }
    }
}
