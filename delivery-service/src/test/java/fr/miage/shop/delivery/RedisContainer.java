package fr.miage.shop.delivery;

import org.testcontainers.containers.GenericContainer;

/** Même version de Redis que dans k8s/base/redis.yaml. */
class RedisContainer extends GenericContainer<RedisContainer> {

    RedisContainer() {
        super("redis:8.2-alpine");
        withExposedPorts(6379);
    }
}
