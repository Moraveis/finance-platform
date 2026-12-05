ALTER TABLE invoice
ADD COLUMN period_start DATE NOT NULL,
ADD COLUMN period_end DATE NOT NULL,
ADD CONSTRAINT uq_subscription_invoice UNIQUE (subscription_id, period_start);