CREATE TABLE IF NOT EXISTS work_orders (
    id BIGSERIAL PRIMARY KEY,
    description VARCHAR(255) NOT NULL,
    status VARCHAR(255) NOT NULL,
    technician VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE
);
