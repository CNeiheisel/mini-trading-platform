package com.connor.trading.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LatestPriceStore {

    private final Map<String, BigDecimal> latest = new ConcurrentHashMap<>();

    public void update(String symbol, BigDecimal price) {
        latest.put(symbol, price);
    }

    public Optional<BigDecimal> get(String symbol) {
        return Optional.ofNullable(latest.get(symbol));
    }

    public Map<String, BigDecimal> snapshot() {
        return Map.copyOf(latest);
    }
}