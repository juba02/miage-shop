package fr.miage.shop.catalog;

import org.springframework.stereotype.Service;

import fr.miage.shop.catalog.grpc.CatalogStockGrpc;
import fr.miage.shop.catalog.grpc.ReserveStockReply;
import fr.miage.shop.catalog.grpc.ReserveStockRequest;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

/** Côté serveur du contrat catalog.proto. */
@Service
public class CatalogStockGrpcService extends CatalogStockGrpc.CatalogStockImplBase {

    private final ProductRepository repository;

    public CatalogStockGrpcService(ProductRepository repository) {
        this.repository = repository;
    }

    @Override
    public void reserveStock(ReserveStockRequest request, StreamObserver<ReserveStockReply> observer) {
        if (request.getQuantity() < 1) {
            observer.onError(error(Status.INVALID_ARGUMENT, "La quantité doit être positive"));
            return;
        }
        Product product;
        try {
            product = repository.reserve(request.getProductId(), request.getQuantity());
        } catch (ProductNotFoundException e) {
            observer.onError(error(Status.NOT_FOUND, e.getReason()));
            return;
        } catch (InsufficientStockException e) {
            observer.onError(error(Status.FAILED_PRECONDITION, e.getMessage()));
            return;
        }
        observer.onNext(ReserveStockReply.newBuilder()
                .setProductName(product.name())
                .setUnitPriceCents(product.price().movePointRight(2).longValueExact())
                .setRemainingStock(product.stock())
                .build());
        observer.onCompleted();
    }

    private static RuntimeException error(Status status, String message) {
        return status.withDescription(message).asRuntimeException();
    }
}
