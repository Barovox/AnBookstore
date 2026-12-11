-- Barovox's schema, copied from database/sql/bookstore.sql.
-- BEGIN/COMMIT, CREATE SCHEMA and SET search_path are removed:
-- Flyway runs each migration in a transaction and creates the "bookstore" schema itself.

CREATE TABLE publisher (
    publisher_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    publisher_name     VARCHAR(150) NOT NULL UNIQUE,
    email              VARCHAR(254),
    phone              VARCHAR(30),
    website            VARCHAR(255),
    address_line       VARCHAR(255),
    city               VARCHAR(100),
    country            VARCHAR(100),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE category (
    category_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_name      VARCHAR(100) NOT NULL UNIQUE,
    description        TEXT,
    parent_category_id BIGINT,
    CONSTRAINT fk_category_parent
        FOREIGN KEY (parent_category_id)
        REFERENCES category(category_id)
        ON DELETE SET NULL,
    CONSTRAINT chk_category_not_own_parent
        CHECK (parent_category_id IS NULL OR parent_category_id <> category_id)
);

CREATE TABLE author (
    author_id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name         VARCHAR(100) NOT NULL,
    last_name          VARCHAR(100) NOT NULL,
    biography          TEXT,
    date_of_birth      DATE,
    country            VARCHAR(100),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE book (
    book_id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    isbn               VARCHAR(17) UNIQUE,
    title              VARCHAR(255) NOT NULL,
    subtitle           VARCHAR(255),
    description        TEXT,
    publisher_id       BIGINT NOT NULL,
    category_id        BIGINT NOT NULL,
    publication_date   DATE,
    edition            VARCHAR(50),
    language           VARCHAR(50) NOT NULL DEFAULT 'Vietnamese',
    page_count         INTEGER,
    format             VARCHAR(30),
    list_price         NUMERIC(12,2) NOT NULL,
    weight_grams       INTEGER,
    cover_image_url    TEXT,
    is_active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_book_publisher
        FOREIGN KEY (publisher_id)
        REFERENCES publisher(publisher_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_book_category
        FOREIGN KEY (category_id)
        REFERENCES category(category_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_book_list_price CHECK (list_price >= 0),
    CONSTRAINT chk_book_page_count CHECK (page_count IS NULL OR page_count > 0),
    CONSTRAINT chk_book_weight CHECK (weight_grams IS NULL OR weight_grams > 0),
    CONSTRAINT chk_book_isbn
        CHECK (isbn IS NULL OR isbn ~ '^(97[89])?[0-9Xx-]{10,17}$')
);

-- Many-to-many relationship between Book and Author.
CREATE TABLE book_author (
    book_id            BIGINT NOT NULL,
    author_id          BIGINT NOT NULL,
    author_order       SMALLINT NOT NULL DEFAULT 1,
    contribution       VARCHAR(50) NOT NULL DEFAULT 'Author',

    PRIMARY KEY (book_id, author_id),
    CONSTRAINT uq_book_author_order UNIQUE (book_id, author_order),
    CONSTRAINT fk_book_author_book
        FOREIGN KEY (book_id) REFERENCES book(book_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_book_author_author
        FOREIGN KEY (author_id) REFERENCES author(author_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_author_order CHECK (author_order > 0)
);

-- Operational inventory is separated from book descriptive data.
CREATE TABLE book_inventory (
    book_id            BIGINT PRIMARY KEY,
    quantity_on_hand   INTEGER NOT NULL DEFAULT 0,
    quantity_reserved  INTEGER NOT NULL DEFAULT 0,
    reorder_level      INTEGER NOT NULL DEFAULT 5,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_inventory_book
        FOREIGN KEY (book_id) REFERENCES book(book_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_inventory_on_hand CHECK (quantity_on_hand >= 0),
    CONSTRAINT chk_inventory_reserved CHECK (
        quantity_reserved >= 0 AND quantity_reserved <= quantity_on_hand
    ),
    CONSTRAINT chk_inventory_reorder CHECK (reorder_level >= 0)
);


CREATE TABLE supplier (
    supplier_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    supplier_name      VARCHAR(150) NOT NULL UNIQUE,
    contact_name       VARCHAR(150),
    email              VARCHAR(254),
    phone              VARCHAR(30),
    tax_code           VARCHAR(50) UNIQUE,
    address_line       VARCHAR(255),
    city               VARCHAR(100),
    country            VARCHAR(100),
    is_active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE purchase_order (
    purchase_order_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    supplier_id        BIGINT NOT NULL,
    order_date         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expected_date      DATE,
    received_date      TIMESTAMPTZ,
    status             VARCHAR(20) NOT NULL DEFAULT 'Draft',
    note               TEXT,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_purchase_supplier
        FOREIGN KEY (supplier_id) REFERENCES supplier(supplier_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_purchase_status
        CHECK (status IN ('Draft', 'Submitted', 'PartiallyReceived',
                          'Received', 'Cancelled')),
    CONSTRAINT chk_purchase_dates
        CHECK (expected_date IS NULL OR expected_date >= order_date::DATE)
);

CREATE TABLE purchase_detail (
    purchase_order_id  BIGINT NOT NULL,
    book_id            BIGINT NOT NULL,
    quantity_ordered   INTEGER NOT NULL,
    quantity_received  INTEGER NOT NULL DEFAULT 0,
    unit_cost          NUMERIC(12,2) NOT NULL,
    discount_percent   NUMERIC(5,2) NOT NULL DEFAULT 0,

    PRIMARY KEY (purchase_order_id, book_id),
    CONSTRAINT fk_purchase_detail_order
        FOREIGN KEY (purchase_order_id)
        REFERENCES purchase_order(purchase_order_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_purchase_detail_book
        FOREIGN KEY (book_id) REFERENCES book(book_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_purchase_quantity
        CHECK (quantity_ordered > 0 AND quantity_received >= 0
               AND quantity_received <= quantity_ordered),
    CONSTRAINT chk_purchase_cost CHECK (unit_cost >= 0),
    CONSTRAINT chk_purchase_discount
        CHECK (discount_percent >= 0 AND discount_percent <= 100)
);


CREATE TABLE customer (
    customer_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name         VARCHAR(100) NOT NULL,
    last_name          VARCHAR(100) NOT NULL,
    email              VARCHAR(254) NOT NULL UNIQUE,
    phone              VARCHAR(30) UNIQUE,
    password_hash      TEXT NOT NULL,
    date_of_birth      DATE,
    is_active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sales_order (
    order_id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id        BIGINT NOT NULL,
    order_date         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    order_status       VARCHAR(20) NOT NULL DEFAULT 'Pending',
    recipient_name     VARCHAR(150) NOT NULL,
    recipient_phone    VARCHAR(30) NOT NULL,
    shipping_address   VARCHAR(255) NOT NULL,
    shipping_city      VARCHAR(100) NOT NULL,
    shipping_postal    VARCHAR(20),
    shipping_country   VARCHAR(100) NOT NULL DEFAULT 'Vietnam',
    shipping_fee       NUMERIC(12,2) NOT NULL DEFAULT 0,
    discount_amount    NUMERIC(12,2) NOT NULL DEFAULT 0,
    customer_note      TEXT,
    completed_at       TIMESTAMPTZ,

    CONSTRAINT fk_sales_order_customer
        FOREIGN KEY (customer_id) REFERENCES customer(customer_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_sales_order_status
        CHECK (order_status IN ('Pending', 'Confirmed', 'Processing',
                                'Shipped', 'Delivered', 'Cancelled',
                                'Returned')),
    CONSTRAINT chk_shipping_fee CHECK (shipping_fee >= 0),
    CONSTRAINT chk_order_discount CHECK (discount_amount >= 0)
);

CREATE TABLE order_details (
    order_id           BIGINT NOT NULL,
    book_id            BIGINT NOT NULL,
    quantity           INTEGER NOT NULL,
    unit_price         NUMERIC(12,2) NOT NULL,
    discount_percent   NUMERIC(5,2) NOT NULL DEFAULT 0,

    PRIMARY KEY (order_id, book_id),
    CONSTRAINT fk_order_details_order
        FOREIGN KEY (order_id) REFERENCES sales_order(order_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_order_details_book
        FOREIGN KEY (book_id) REFERENCES book(book_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_order_quantity CHECK (quantity > 0),
    CONSTRAINT chk_order_unit_price CHECK (unit_price >= 0),
    CONSTRAINT chk_order_discount_percent
        CHECK (discount_percent >= 0 AND discount_percent <= 100)
);


CREATE TABLE payment_type (
    payment_type_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type_name          VARCHAR(50) NOT NULL UNIQUE,
    description        TEXT,
    is_active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE payment (
    payment_id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id           BIGINT NOT NULL,
    payment_type_id    BIGINT NOT NULL,
    amount             NUMERIC(12,2) NOT NULL,
    payment_status     VARCHAR(20) NOT NULL DEFAULT 'Pending',
    transaction_ref    VARCHAR(150) UNIQUE,
    paid_at            TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_payment_order
        FOREIGN KEY (order_id) REFERENCES sales_order(order_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_payment_type
        FOREIGN KEY (payment_type_id) REFERENCES payment_type(payment_type_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_payment_amount CHECK (amount > 0),
    CONSTRAINT chk_payment_status
        CHECK (payment_status IN ('Pending', 'Succeeded', 'Failed',
                                  'Refunded', 'Cancelled'))
);


CREATE INDEX idx_book_title ON book(title);
CREATE INDEX idx_book_category ON book(category_id);
CREATE INDEX idx_book_publisher ON book(publisher_id);
CREATE INDEX idx_book_author_author ON book_author(author_id);

CREATE INDEX idx_purchase_order_supplier ON purchase_order(supplier_id);
CREATE INDEX idx_purchase_order_date ON purchase_order(order_date);
CREATE INDEX idx_purchase_detail_book ON purchase_detail(book_id);

CREATE INDEX idx_sales_order_customer ON sales_order(customer_id);
CREATE INDEX idx_sales_order_date ON sales_order(order_date);
CREATE INDEX idx_sales_order_status ON sales_order(order_status);
CREATE INDEX idx_order_details_book ON order_details(book_id);

CREATE INDEX idx_payment_order ON payment(order_id);
CREATE INDEX idx_payment_type ON payment(payment_type_id);
CREATE INDEX idx_payment_status ON payment(payment_status);


INSERT INTO payment_type (type_name, description) VALUES
    ('Cash on Delivery', 'Pay when the order is delivered'),
    ('Bank Transfer', 'Payment by bank transfer'),
    ('E-Wallet', 'Payment through an electronic wallet'),
    ('Credit/Debit Card', 'Payment by credit or debit card');
