package fr.miage.shop.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Envoie des événements dans un vrai Redis et vérifie la livraison enregistrée dans PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class DeliveryTest {

    private static final String KEY = "events:orders";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    @ServiceConnection(name = "redis")
    static final RedisContainer REDIS = new RedisContainer();

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private DeliveryRepository repository;

    @Autowired
    private MockMvc mvc;

    @Test
    void buildsDeliveryFromEvents() throws Exception {
        UUID order = UUID.randomUUID();
        send(order, "OrderCreated", "");
        send(order, "ProductAdded", ", \"productName\": \"Sweat Miage\", \"quantity\": 2");
        send(order, "ProductAdded", ", \"productName\": \"Sweat Miage\", \"quantity\": 1");
        send(order, "DeliveryAddressSet", ", \"address\": \"1 rue du Test, Orsay\"");
        send(order, "OrderPaid", ", \"total\": 104.70");

        waitUntil(() -> hasStatus(order, Delivery.Status.PREPARING));

        mvc.perform(get("/api/deliveries/" + order))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items['Sweat Miage']").value(3))
                .andExpect(jsonPath("$.address").value("1 rue du Test, Orsay"))
                .andExpect(jsonPath("$.status").value("PREPARING"));
    }

    @Test
    void countsADuplicatedEventOnce() {
        UUID order = UUID.randomUUID();
        String event = event(UUID.randomUUID(), order, "ProductAdded",
                ", \"productName\": \"Carnet A5\", \"quantity\": 1");
        redis.opsForList().rightPush(KEY, event);
        redis.opsForList().rightPush(KEY, event);
        send(order, "OrderPaid", "");

        waitUntil(() -> hasStatus(order, Delivery.Status.PREPARING));

        assertThat(repository.findByOrderId(order).orElseThrow().items()).containsEntry("Carnet A5", 1);
    }

    @Test
    void setsAsideInvalidEventsAndContinues() {
        UUID order = UUID.randomUUID();
        redis.opsForList().rightPush(KEY, "pas du json");
        send(order, "TypeInconnu", "");
        redis.opsForList().rightPush(KEY, "{\"type\": \"OrderPaid\", \"payload\": {\"orderId\": \"" + order + "\"}}");
        send(order, "OrderPaid", "");

        waitUntil(() -> hasStatus(order, Delivery.Status.PREPARING));

        assertThat(redis.opsForList().size(KEY + ":rejected")).isEqualTo(3);
        waitUntil(() -> redis.opsForList().size(KEY + ":processing") == 0);
    }

    @Test
    void resumesAnEventInterruptedByACrash() {
        UUID order = UUID.randomUUID();
        // Événement pris dans la liste par un pod arrêté avant la fin du traitement
        redis.opsForList().rightPush(KEY + ":processing", event(UUID.randomUUID(), order, "OrderPaid", ""));

        waitUntil(() -> hasStatus(order, Delivery.Status.PREPARING));
    }

    @Test
    void returns404ForUnknownOrder() throws Exception {
        mvc.perform(get("/api/deliveries/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void exposesKubernetesProbes() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    private boolean hasStatus(UUID order, Delivery.Status status) {
        return repository.findByOrderId(order).filter(delivery -> delivery.status() == status).isPresent();
    }

    private void send(UUID order, String type, String extraPayload) {
        redis.opsForList().rightPush(KEY, event(UUID.randomUUID(), order, type, extraPayload));
    }

    private static String event(UUID eventId, UUID order, String type, String extraPayload) {
        return """
                {"eventId": "%s", "type": "%s", "version": 1, "occurredAt": "2027-01-06T10:00:00Z",
                 "payload": {"orderId": "%s"%s}}""".formatted(eventId, type, order, extraPayload);
    }

    private static void waitUntil(BooleanSupplier condition) {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
        assertThat(condition.getAsBoolean()).as("condition atteinte en moins de 10 s").isTrue();
    }
}
