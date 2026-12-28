-- Category entity (Person 2) maps created_at, but V1 created the table without it.
ALTER TABLE category
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;
