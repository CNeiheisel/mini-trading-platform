package com.connor.trading.model;

import java.math.BigDecimal;
import java.time.Instant;

public record Tick(String symbol, BigDecimal price, Instant timestamp) {}