CREATE TABLE delivery (
    order_id UUID PRIMARY KEY,
    address  VARCHAR(200),
    status   VARCHAR(30) NOT NULL
);

CREATE TABLE delivery_item (
    order_id     UUID         NOT NULL REFERENCES delivery (order_id),
    product_name VARCHAR(100) NOT NULL,
    quantity     INTEGER      NOT NULL,
    PRIMARY KEY (order_id, product_name)
);

-- Événements déjà traités, pour ignorer les doublons
CREATE TABLE handled_event (
    event_id UUID PRIMARY KEY
);
