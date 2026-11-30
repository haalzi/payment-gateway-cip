CREATE TABLE transactions (
    id                 UUID          NOT NULL,
    order_id           VARCHAR(64)   NOT NULL,
    channel            VARCHAR(30)   NOT NULL,
    amount             NUMERIC(19, 2) NOT NULL,
    account            VARCHAR(50)   NOT NULL,
    currency           VARCHAR(3)    NOT NULL DEFAULT 'IDR',
    payment_method     VARCHAR(30)   NOT NULL,
    status             VARCHAR(20)   NOT NULL,
    corebank_reference VARCHAR(64),
    biller_reference   VARCHAR(64),
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT pk_transactions PRIMARY KEY (id),
    CONSTRAINT uk_transactions_order_id UNIQUE (order_id),
    CONSTRAINT ck_transactions_channel CHECK (channel IN ('MOBILE_BANKING', 'INTERNET_BANKING', 'ATM')),
    CONSTRAINT ck_transactions_status CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    CONSTRAINT ck_transactions_amount_positive CHECK (amount > 0)
);

CREATE INDEX idx_transactions_status ON transactions (status);
CREATE INDEX idx_transactions_created_at ON transactions (created_at DESC);
CREATE INDEX idx_transactions_account ON transactions (account);
