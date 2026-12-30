package fr.miage.shop.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import fr.miage.shop.catalog.grpc.CatalogStockGrpc;
import fr.miage.shop.catalog.grpc.ReserveStockReply;
import fr.miage.shop.catalog.grpc.ReserveStockRequest;
import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/** Appelle le vrai serveur gRPC, avec un vrai PostgreSQL dans Docker. */
@SpringBootTest(properties = "grpc.server.port=0")
@Testcontainers
class CatalogStockGrpcTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private GrpcServer server;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ProductRepository repository;

    private ManagedChannel channel;
    private CatalogStockGrpc.CatalogStockBlockingStub catalog;

    @BeforeEach
    void connect() {
        jdbc.sql("UPDATE product SET stock = 25 WHERE id = 1").update();
        channel = Grpc.newChannelBuilder("localhost:" + server.port(), InsecureChannelCredentials.create()).build();
        catalog = CatalogStockGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void disconnect() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void reservesStockAndReturnsPrice() {
        ReserveStockReply reply = reserve(1, 3);

        assertThat(reply.getProductName()).isEqualTo("Sweat Miage");
        assertThat(reply.getUnitPriceCents()).isEqualTo(3490);
        assertThat(reply.getRemainingStock()).isEqualTo(22);
        assertThat(repository.findById(1).orElseThrow().stock()).isEqualTo(22);
    }

    @Test
    void refusesUnknownProduct() {
        assertStatus(999, 1, Status.Code.NOT_FOUND);
    }

    @Test
    void refusesMoreThanAvailableAndKeepsStock() {
        assertStatus(1, 26, Status.Code.FAILED_PRECONDITION);
        assertThat(repository.findById(1).orElseThrow().stock()).isEqualTo(25);
    }

    @Test
    void refusesInvalidQuantity() {
        assertStatus(1, 0, Status.Code.INVALID_ARGUMENT);
        assertStatus(1, -5, Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void neverSellsMoreThanStockWithParallelOrders() {
        AtomicInteger accepted = new AtomicInteger();
        IntStream.range(0, 60).parallel().forEach(i -> {
            try {
                reserve(1, 1);
                accepted.incrementAndGet();
            } catch (StatusRuntimeException e) {
                assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION);
            }
        });

        assertThat(accepted).hasValue(25);
        assertThat(repository.findById(1).orElseThrow().stock()).isZero();
    }

    private ReserveStockReply reserve(long productId, int quantity) {
        return catalog.reserveStock(ReserveStockRequest.newBuilder()
                .setProductId(productId).setQuantity(quantity).build());
    }

    private void assertStatus(long productId, int quantity, Status.Code expected) {
        assertThatThrownBy(() -> reserve(productId, quantity))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(expected));
    }
}
