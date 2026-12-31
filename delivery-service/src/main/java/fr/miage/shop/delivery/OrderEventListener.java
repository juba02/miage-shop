package fr.miage.shop.delivery;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.NestedRuntimeException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.ListOperations.MoveFrom;
import org.springframework.data.redis.core.ListOperations.MoveTo;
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
    private final String processing;
    private volatile boolean running;
    private Thread thread;

    public OrderEventListener(StringRedisTemplate redis, ObjectMapper json, DeliveryRepository repository,
            @Value("${events.key}") String key) {
        this.redis = redis;
        this.json = json;
        this.repository = repository;
        this.key = key;
        this.processing = key + ":processing";
    }

    private void listen() {
        while (running) {
            try {
                String event = next();
                if (event != null) {
                    handle(event);
                    redis.opsForList().remove(processing, 1, event);
                }
            } catch (NestedRuntimeException e) {
                // L'événement reste dans la liste "processing" et sera repris
                if (running) {
                    log.warn("Redis ou PostgreSQL injoignable, nouvel essai dans 1 s");
                    pause();
                }
            }
        }
    }

    /**
     * Reprend d'abord un événement interrompu. Sinon, attend jusqu'à 2 s le suivant et le déplace
     * dans "processing" : il n'est jamais seulement dans la mémoire du pod.
     */
    private String next() {
        String interrupted = redis.opsForList().index(processing, 0);
        return interrupted != null ? interrupted
                : redis.opsForList().move(MoveFrom.fromHead(key), MoveTo.toTail(processing), WAIT);
    }

    private void handle(String event) {
        try {
            repository.apply(json.readValue(event, OrderEvent.class));
        } catch (JsonProcessingException | IllegalArgumentException | NullPointerException
                | DataIntegrityViolationException e) {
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
