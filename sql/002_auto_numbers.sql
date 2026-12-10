-- Миграция 1 → 2. Выполняется initialize() внутри общей транзакции.
-- Существующие ручные номера сохраняются. Дубликаты AUTO- нужно разобрать до миграции.
CREATE UNIQUE INDEX orders_auto_number_uq ON orders(order_number)
WHERE order_number GLOB 'AUTO-*';

CREATE TABLE order_number_sequence (
    sequence_id INTEGER PRIMARY KEY CHECK (sequence_id = 1),
    last_value INTEGER NOT NULL CHECK (last_value >= 0)
) STRICT;
INSERT INTO order_number_sequence(sequence_id, last_value) VALUES (1, 0);
