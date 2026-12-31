package fr.miage.shop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.jayway.jsonpath.JsonPath;

import fr.miage.shop.catalog.grpc.CatalogStockGrpc;
import fr.miage.shop.catalog.grpc.ReserveStockReply;
import fr.miage.shop.catalog.grpc.ReserveStockRequest;
import io.grpc.Grpc;
import io.grpc.InsecureServerCredentials;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

/** Teste l'API avec un faux catalogue qui répond en vrai gRPC et de vrais PostgreSQL et Redis dans Docker. */
@SpringBootTest
@Testcontainers
@AutoConfigureMockMvc
class OrderApiTest {

    private static final long SWEAT = 1;
    private static final long SOLD_OUT = 4;
    private static final long TOO_SLOW = 5;
    private static final long CATALOG_DOWN = 6;

    private static final Server CATALOG = startFakeCatalog();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    @ServiceConnection(name = "redis")
    static final RedisContainer REDIS = new RedisContainer();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private StringRedisTemplate redis;

    @DynamicPropertySource
    static void catalogAddress(DynamicPropertyRegistry registry) {
        registry.add("catalog.grpc.target", () -> "localhost:" + CATALOG.getPort());
        registry.add("catalog.grpc.timeout", () -> "3s");
    }

    @AfterAll
    static void stopFakeCatalog() {
        CATALOG.shutdownNow();
    }

    @Test
    void createsAnEmptyOrder() throws Exception {
        mvc.perform(post("/api/orders"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.lines.length()").value(0))
                .andExpect(jsonPath("$.total").value(0.0));
    }

    @Test
    void addsItemsAndComputesTotal() throws Exception {
        String id = createOrder();

        addItem(id, SWEAT, 2).andExpect(status().isOk());
        addItem(id, SWEAT, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].productName").value("Sweat Miage"))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(34.90))
                .andExpect(jsonPath("$.total").value(104.70));

        mvc.perform(get("/api/orders/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].quantity").value(3));
    }

    @Test
    void translatesCatalogErrorsAndLeavesOrderUnchanged() throws Exception {
        String id = createOrder();

        addItem(id, 999, 1).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Produit 999 introuvable"));
        addItem(id, SOLD_OUT, 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Stock insuffisant"));
        addItem(id, TOO_SLOW, 1).andExpect(status().isServiceUnavailable());
        addItem(id, CATALOG_DOWN, 1).andExpect(status().isServiceUnavailable());

        mvc.perform(get("/api/orders/" + id)).andExpect(jsonPath("$.lines.length()").value(0));
    }

    @Test
    void refusesInvalidRequests() throws Exception {
        String id = createOrder();

        addItem(id, SWEAT, 0).andExpect(status().isBadRequest());
        addItem(id, SWEAT, 101).andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders/" + id + "/items").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void returns404ForUnknownOrder() throws Exception {
        String unknown = UUID.randomUUID().toString();

        mvc.perform(get("/api/orders/" + unknown)).andExpect(status().isNotFound());
        addItem(unknown, SWEAT, 1).andExpect(status().isNotFound());
    }

    @Test
    void exposesKubernetesProbes() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void paysAnOrderThenLocksIt() throws Exception {
        String id = createOrder();
        String url = "/api/orders/" + id;

        mvc.perform(post(url + "/payment")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La commande est vide"));
        addItem(id, SWEAT, 1).andExpect(status().isOk());
        mvc.perform(post(url + "/payment")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Il manque l'adresse de livraison"));
        setAddress(id, "").andExpect(status().isBadRequest());
        setAddress(id, "1 rue du Test, Orsay").andExpect(status().isOk());
        mvc.perform(post(url + "/payment")).andExpect(status().isOk()).andExpect(jsonPath("$.paid").value(true));

        mvc.perform(post(url + "/payment")).andExpect(status().isConflict());
        setAddress(id, "2 rue du Test, Orsay").andExpect(status().isConflict());
        addItem(id, SWEAT, 1).andExpect(status().isConflict());
    }

    @Test
    void publishesEventsInOrder() throws Exception {
        String id = createOrder();
        addItem(id, SWEAT, 2);
        setAddress(id, "1 rue du Test, Orsay");
        mvc.perform(post("/api/orders/" + id + "/payment"));

        List<String> events = List.of();
        for (int i = 0; i < 50 && events.size() < 4; i++) {
            Thread.sleep(100);
            events = redis.opsForList().range("events:orders", 0, -1).stream()
                    .filter(event -> event.contains(id)).toList();
        }

        assertThat(events).extracting(event -> JsonPath.<String>read(event, "$.type"))
                .containsExactly("OrderCreated", "ProductAdded", "DeliveryAddressSet", "OrderPaid");
        assertThat(JsonPath.<Integer>read(events.get(1), "$.payload.quantity")).isEqualTo(2);
        assertThat(JsonPath.<String>read(events.get(0), "$.occurredAt")).endsWith("Z");
    }

    private ResultActions setAddress(String orderId, String address) throws Exception {
        return mvc.perform(put("/api/orders/" + orderId + "/address")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"address\": \"%s\"}".formatted(address)));
    }

    private String createOrder() throws Exception {
        String body = mvc.perform(post("/api/orders")).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions addItem(String orderId, long productId, int quantity) throws Exception {
        return mvc.perform(post("/api/orders/" + orderId + "/items")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\": %d, \"quantity\": %d}".formatted(productId, quantity)));
    }

    private static Server startFakeCatalog() {
        try {
            return Grpc.newServerBuilderForPort(0, InsecureServerCredentials.create())
                    .addService(new FakeCatalog()).build().start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static class FakeCatalog extends CatalogStockGrpc.CatalogStockImplBase {

        @Override
        public void reserveStock(ReserveStockRequest request, StreamObserver<ReserveStockReply> observer) {
            long id = request.getProductId();
            if (id == SWEAT) {
                observer.onNext(ReserveStockReply.newBuilder()
                        .setProductName("Sweat Miage").setUnitPriceCents(3490).setRemainingStock(10).build());
                observer.onCompleted();
            } else if (id == SOLD_OUT) {
                observer.onError(Status.FAILED_PRECONDITION
                        .withDescription("Stock insuffisant").asRuntimeException());
            } else if (id == CATALOG_DOWN) {
                observer.onError(Status.UNAVAILABLE.asRuntimeException());
            } else if (id != TOO_SLOW) { // TOO_SLOW : aucune réponse, le délai du client expire
                observer.onError(Status.NOT_FOUND
                        .withDescription("Produit " + id + " introuvable").asRuntimeException());
            }
        }
    }
}
