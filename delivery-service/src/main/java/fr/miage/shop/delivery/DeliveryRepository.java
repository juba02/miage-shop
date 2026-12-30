package fr.miage.shop.delivery;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class DeliveryRepository {

    private final JdbcClient jdbc;

    public DeliveryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Delivery> findByOrderId(UUID orderId) {
        return jdbc.sql("SELECT address, status FROM delivery WHERE order_id = :id")
                .param("id", orderId)
                .query((row, n) -> new Delivery(orderId, findItems(orderId), row.getString("address"),
                        Delivery.Status.valueOf(row.getString("status"))))
                .optional();
    }

    /** L'événement et son effet sont enregistrés ensemble. Reçu deux fois, il n'est compté qu'une fois. */
    @Transactional
    public void apply(OrderEvent event) {
        int inserted = jdbc.sql("INSERT INTO handled_event (event_id) VALUES (:id) ON CONFLICT DO NOTHING")
                .param("id", event.eventId()).update();
        if (inserted == 0) {
            return;
        }
        UUID orderId = UUID.fromString(event.payload().required("orderId").asText());
        Delivery delivery = findByOrderId(orderId).orElse(Delivery.waiting(orderId));
        save(switch (event.type()) {
            case "OrderCreated" -> delivery;
            case "ProductAdded" -> delivery.withItem(event.payload().required("productName").asText(),
                    event.payload().required("quantity").asInt());
            case "DeliveryAddressSet" -> delivery.withAddress(event.payload().required("address").asText());
            case "OrderPaid" -> delivery.paid();
            default -> throw new IllegalArgumentException("Type d'événement inconnu : " + event.type());
        });
    }

    private void save(Delivery delivery) {
        int updated = write("UPDATE delivery SET address = :address, status = :status WHERE order_id = :id", delivery);
        if (updated == 0) {
            write("INSERT INTO delivery (order_id, address, status) VALUES (:id, :address, :status)", delivery);
        }
        jdbc.sql("DELETE FROM delivery_item WHERE order_id = :id").param("id", delivery.orderId()).update();
        delivery.items().forEach((name, quantity) -> jdbc
                .sql("INSERT INTO delivery_item (order_id, product_name, quantity) VALUES (:id, :name, :quantity)")
                .param("id", delivery.orderId()).param("name", name).param("quantity", quantity).update());
    }

    private int write(String sql, Delivery delivery) {
        return jdbc.sql(sql)
                .param("id", delivery.orderId())
                .param("address", delivery.address())
                .param("status", delivery.status().name())
                .update();
    }

    private Map<String, Integer> findItems(UUID orderId) {
        Map<String, Integer> items = new TreeMap<>();
        jdbc.sql("SELECT product_name, quantity FROM delivery_item WHERE order_id = :id")
                .param("id", orderId)
                .query(row -> {
                    items.put(row.getString("product_name"), row.getInt("quantity"));
                });
        return items;
    }
}
