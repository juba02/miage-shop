package fr.miage.shop.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Le service lancé seul fonctionne avec H2, sans PostgreSQL ni Redis. */
@SpringBootTest
class OrderOnH2Test {

    @Autowired
    private OrderService orders;

    @Test
    void savesAnOrder() {
        Order order = orders.create();
        orders.setDeliveryAddress(order.id(), "1 rue du Test, Orsay");

        assertThat(orders.findById(order.id()).deliveryAddress()).isEqualTo("1 rue du Test, Orsay");
    }
}
