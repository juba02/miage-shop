CREATE TABLE orders (
    id               UUID PRIMARY KEY,
    delivery_address VARCHAR(200),
    paid             BOOLEAN NOT NULL
);

CREATE TABLE order_line (
    order_id     UUID           NOT NULL REFERENCES orders (id),
    line_number  INTEGER        NOT NULL,
    product_id   BIGINT         NOT NULL,
    product_name VARCHAR(100)   NOT NULL,
    unit_price   NUMERIC(10, 2) NOT NULL,
    quantity     INTEGER        NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (order_id, line_number)
);

-- Événements enregistrés avec la commande, en attente d'envoi vers Redis
CREATE TABLE outbox (
    id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event TEXT NOT NULL
);
