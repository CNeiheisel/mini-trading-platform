package com.connor.trading.orderbook;

import java.math.BigDecimal;

public record PriceLevel(BigDecimal price, long quantity, int orders) {}