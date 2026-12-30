CREATE TABLE product (
    id          BIGINT PRIMARY KEY,
    name        VARCHAR(100)   NOT NULL,
    description VARCHAR(500)   NOT NULL,
    price       NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    stock       INTEGER        NOT NULL CHECK (stock >= 0)
);

INSERT INTO product (id, name, description, price, stock) VALUES
    (1, 'Sweat Miage', 'Sweat à capuche, coton bio', 34.90, 25),
    (2, 'Gourde inox', 'Gourde isotherme 500 ml', 18.50, 40),
    (3, 'Carnet A5', 'Carnet pointillé, 120 pages', 7.90, 100),
    (4, 'Tote bag', 'Sac en toile épaisse', 12.00, 0);
