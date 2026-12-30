package fr.miage.shop.catalog;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import io.grpc.BindableService;
import io.grpc.Grpc;
import io.grpc.InsecureServerCredentials;
import io.grpc.Server;

/** Démarre et arrête le serveur gRPC en même temps que Spring, à côté du serveur REST. */
@Component
public class GrpcServer implements SmartLifecycle {

    private final Server server;
    private volatile boolean running;

    // Sans chiffrement ici : Istio s'en charge (mTLS) à l'étape 6
    public GrpcServer(List<BindableService> services, @Value("${grpc.server.port}") int port) {
        this.server = Grpc.newServerBuilderForPort(port, InsecureServerCredentials.create())
                .addServices(services.stream().map(BindableService::bindService).toList())
                .build();
    }

    @Override
    public void start() {
        try {
            server.start();
            running = true;
        } catch (IOException e) {
            throw new UncheckedIOException("Le serveur gRPC n'a pas pu démarrer", e);
        }
    }

    @Override
    public void stop() {
        running = false;
        server.shutdown();
        try {
            // Laisse finir les appels en cours
            if (!server.awaitTermination(10, TimeUnit.SECONDS)) {
                server.shutdownNow();
            }
        } catch (InterruptedException e) {
            server.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    public int port() {
        return server.getPort();
    }
}
