-- Person 3 tables added after the base bookstore schema.
-- Existing customer, book, sales_order and order_details tables are reused.

CREATE TABLE cart_items (
    cart_item_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customer(customer_id) ON UPDATE CASCADE ON DELETE CASCADE,
    book_id BIGINT NOT NULL REFERENCES book(book_id) ON UPDATE CASCADE ON DELETE CASCADE,
    quantity INTEGER NOT NULL CHECK (quantity > 0 AND quantity <= 99),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cart_customer_book UNIQUE (customer_id, book_id)
);
CREATE INDEX idx_cart_customer ON cart_items(customer_id);

CREATE TABLE wishlist_items (
    wishlist_item_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customer(customer_id) ON UPDATE CASCADE ON DELETE CASCADE,
    book_id BIGINT NOT NULL REFERENCES book(book_id) ON UPDATE CASCADE ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_wishlist_customer_book UNIQUE (customer_id, book_id)
);
CREATE INDEX idx_wishlist_customer ON wishlist_items(customer_id);

CREATE TABLE view_history (
    view_history_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customer(customer_id) ON UPDATE CASCADE ON DELETE CASCADE,
    book_id BIGINT NOT NULL REFERENCES book(book_id) ON UPDATE CASCADE ON DELETE CASCADE,
    viewed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_view_history_customer_time ON view_history(customer_id, viewed_at DESC);
CREATE INDEX idx_view_history_book ON view_history(book_id);
