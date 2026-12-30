package fr.miage.shop.order;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import fr.miage.shop.catalog.grpc.CatalogStockGrpc;
import fr.miage.shop.catalog.grpc.ReserveStockReply;
import fr.miage.shop.catalog.grpc.ReserveStockRequest;
import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;

/** Côté client du contrat catalog.proto. Traduit les erreurs gRPC en codes HTTP. */
@Component
public class CatalogClient {

    private final ManagedChannel channel;
    private final CatalogStockGrpc.CatalogStockBlockingStub catalog;
    private final Duration timeout;

    // Sans chiffrement ici : Istio s'en charge (mTLS) à l'étape 6
    public CatalogClient(@Value("${catalog.grpc.target}") String target,
            @Value("${catalog.grpc.timeout}") Duration timeout) {
        this.channel = Grpc.newChannelBuilder(target, InsecureChannelCredentials.create()).build();
        // Ouvre la connexion dès le démarrage, sinon le premier client attend
        this.channel.getState(true);
        this.catalog = CatalogStockGrpc.newBlockingStub(channel);
        this.timeout = timeout;
    }

    public OrderLine reserve(long productId, int quantity) {
        ReserveStockRequest request = ReserveStockRequest.newBuilder()
                .setProductId(productId)
                .setQuantity(quantity)
                .build();
        try {
            ReserveStockReply reply = catalog
                    .withDeadlineAfter(timeout.toMillis(), TimeUnit.MILLISECONDS)
                    .reserveStock(request);
            return new OrderLine(productId, reply.getProductName(),
                    BigDecimal.valueOf(reply.getUnitPriceCents(), 2), quantity);
        } catch (StatusRuntimeException e) {
            throw switch (e.getStatus().getCode()) {
                case NOT_FOUND -> new ResponseStatusException(HttpStatus.NOT_FOUND, e.getStatus().getDescription());
                case FAILED_PRECONDITION ->
                    new ResponseStatusException(HttpStatus.CONFLICT, e.getStatus().getDescription());
                case UNAVAILABLE, DEADLINE_EXCEEDED ->
                    new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalogue indisponible", e);
                default -> new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Réponse inattendue du catalogue", e);
            };
        }
    }

    @PreDestroy
    void close() {
        channel.shutdownNow();
    }
}
