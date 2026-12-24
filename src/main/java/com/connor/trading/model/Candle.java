package com.connor.trading.model;

import java.math.BigDecimal;
import java.time.Instant;

public record Candle(
        String symbol,
        Instant windowStart,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        long tickCount) {

    public static Candle start(String symbol, Instant windowStart, BigDecimal price) {
        return new Candle(symbol, windowStart, price, price, price, price, 1);
    }

    public Candle with(BigDecimal price) {
        return new Candle(
                symbol,
                windowStart,
                open,
                price.max(high),
                price.min(low),
                price,
                tickCount + 1);
    }
}