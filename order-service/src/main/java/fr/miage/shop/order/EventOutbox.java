package fr.miage.shop.order;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedRuntimeException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Table d'attente entre les commandes et Redis. L'événement est enregistré dans la même transaction
 * que la commande : soit les deux existent, soit aucun. Si Redis est arrêté, l'envoi reprend à son retour.
 */
@Component
public class EventOutbox {

    private static final Logger log = LoggerFactory.getLogger(EventOutbox.class);

    private record Row(long id, String event) {
    }

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final String key;

    public EventOutbox(JdbcClient jdbc, TransactionTemplate transaction, StringRedisTemplate redis, ObjectMapper json,
            @Value("${events.key}") String key) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.redis = redis;
        this.json = json;
        this.key = key;
    }

    public void add(OrderEvent event) {
        try {
            jdbc.sql("INSERT INTO outbox (event) VALUES (:event)")
                    .param("event", json.writeValueAsString(event)).update();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Événement impossible à écrire en JSON", e);
        }
    }

    @Scheduled(fixedDelay = 500)
    void publish() {
        try {
            transaction.executeWithoutResult(status -> publishPending());
        } catch (NestedRuntimeException e) {
            log.warn("Envoi des événements reporté : {}", e.getMessage());
        }
    }

    /** En cas d'arrêt entre l'envoi et la suppression, l'événement repart : le récepteur ignore les doublons. */
    private void publishPending() {
        List<Row> rows = jdbc.sql("SELECT id, event FROM outbox ORDER BY id LIMIT 100 FOR UPDATE")
                .query(Row.class).list();
        if (!rows.isEmpty()) {
            redis.opsForList().rightPushAll(key, rows.stream().map(Row::event).toList());
            jdbc.sql("DELETE FROM outbox WHERE id IN (:ids)").param("ids", rows.stream().map(Row::id).toList())
                    .update();
        }
    }
}
