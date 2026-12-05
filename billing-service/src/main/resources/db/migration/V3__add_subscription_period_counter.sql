ALTER TABLE customer ADD COLUMN version BIGINT NOT NULL;
ALTER TABLE plan ADD COLUMN version BIGINT NOT NULL;

ALTER TABLE subscription
ADD COLUMN current_subscription_period INTEGER NOT NULL DEFAULT 1 CHECK (current_subscription_period >= 0),
ADD COLUMN version BIGINT NOT NULL;

CREATE UNIQUE INDEX uq_subscription_customer_active ON subscription (customer_id) where status = 'ACTIVE';