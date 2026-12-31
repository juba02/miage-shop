package fr.miage.shop.delivery;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Lit la liste Redis en continu, événement par événement. */
@Component
public class OrderEventListener implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);
    private static final Duration WAIT = Duration.ofSeconds(2);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final DeliveryRepository repository;
    private final String key;
    private volatile boolean running;
    private Thread thread;

    public OrderEventListener(StringRedisTemplate redis, ObjectMapper json, DeliveryRepository repository,
            @Value("${events.key}") String key) {
        this.redis = redis;
        this.json = json;
        this.repository = repository;
        this.key = key;
    }

    private void listen() {
        while (running) {
            try {
                // LPOP bloquant : attend jusqu'à 2 s qu'un événement arrive
                String event = redis.opsForList().leftPop(key, WAIT);
                if (event != null) {
                    handle(event);
                }
            } catch (DataAccessException e) {
                if (running) {
                    log.warn("Redis injoignable, nouvel essai dans 1 s");
                    pause();
                }
            }
        }
    }

    private void handle(String event) {
        try {
            repository.apply(json.readValue(event, OrderEvent.class));
        } catch (JsonProcessingException | RuntimeException e) {
            // Mis de côté pour être examiné, sans bloquer les événements suivants
            log.error("Événement illisible, déplacé dans {}:rejected", key, e);
            redis.opsForList().rightPush(key + ":rejected", event);
        }
    }

    private void pause() {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            running = false;
        }
    }

    @Override
    public void start() {
        running = true;
        thread = Thread.ofPlatform().name("order-events").start(this::listen);
    }

    /** Laisse finir l'événement en cours avant d'arrêter le pod. */
    @Override
    public void stop() {
        running = false;
        try {
            thread.join(WAIT.plusSeconds(3));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
