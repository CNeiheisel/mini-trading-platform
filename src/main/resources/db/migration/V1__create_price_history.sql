CREATE TABLE price_history (
    id         BIGSERIAL PRIMARY KEY,
    symbol     VARCHAR(16)    NOT NULL,
    price      NUMERIC(18, 4) NOT NULL,
    ts         TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_price_history_symbol_ts ON price_history (symbol, ts DESC);