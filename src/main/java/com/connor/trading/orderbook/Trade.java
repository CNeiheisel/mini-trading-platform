package com.connor.trading.orderbook;

import java.math.BigDecimal;
import java.time.Instant;

public record Trade(
        String symbol,
        BigDecimal price,
        long quantity,
        String buyOrderId,
        String sellOrderId,
        Instant timestamp) {}