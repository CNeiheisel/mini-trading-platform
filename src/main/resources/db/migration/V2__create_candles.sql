CREATE TABLE candles (
    symbol       VARCHAR(16)    NOT NULL,
    window_start TIMESTAMPTZ    NOT NULL,
    open         NUMERIC(18, 4) NOT NULL,
    high         NUMERIC(18, 4) NOT NULL,
    low          NUMERIC(18, 4) NOT NULL,
    close        NUMERIC(18, 4) NOT NULL,
    tick_count   BIGINT         NOT NULL,
    PRIMARY KEY (symbol, window_start)
);