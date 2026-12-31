package fr.miage.shop.order;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OrderRepository {

    private static final String SELECT = "SELECT id, delivery_address, paid FROM orders WHERE id = :id";

    private final JdbcClient jdbc;

    public OrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Order> findById(UUID id) {
        return find(SELECT, id);
    }

    /** Verrouille la commande jusqu'à la fin de la transaction : une seule modification à la fois. */
    public Optional<Order> findByIdForUpdate(UUID id) {
        return find(SELECT + " FOR UPDATE", id);
    }

    public Order save(Order order) {
        int updated = write("UPDATE orders SET delivery_address = :address, paid = :paid WHERE id = :id", order);
        if (updated == 0) {
            write("INSERT INTO orders (id, delivery_address, paid) VALUES (:id, :address, :paid)", order);
        }
        jdbc.sql("DELETE FROM order_line WHERE order_id = :id").param("id", order.id()).update();
        for (int i = 0; i < order.lines().size(); i++) {
            OrderLine line = order.lines().get(i);
            jdbc.sql("""
                    INSERT INTO order_line (order_id, line_number, product_id, product_name, unit_price, quantity)
                    VALUES (:orderId, :number, :productId, :productName, :unitPrice, :quantity)""")
                    .param("orderId", order.id())
                    .param("number", i)
                    .param("productId", line.productId())
                    .param("productName", line.productName())
                    .param("unitPrice", line.unitPrice())
                    .param("quantity", line.quantity())
                    .update();
        }
        return order;
    }

    private int write(String sql, Order order) {
        return jdbc.sql(sql)
                .param("id", order.id())
                .param("address", order.deliveryAddress())
                .param("paid", order.paid())
                .update();
    }

    private Optional<Order> find(String sql, UUID id) {
        return jdbc.sql(sql).param("id", id)
                .query((row, n) -> new Order(id, List.of(), row.getString("delivery_address"), row.getBoolean("paid")))
                .optional()
                .map(order -> new Order(id, findLines(id), order.deliveryAddress(), order.paid()));
    }

    private List<OrderLine> findLines(UUID id) {
        return jdbc.sql("""
                SELECT product_id, product_name, unit_price, quantity
                FROM order_line WHERE order_id = :id ORDER BY line_number""")
                .param("id", id).query(OrderLine.class).list();
    }
}
