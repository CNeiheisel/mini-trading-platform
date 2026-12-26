package com.connor.trading.orderbook;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class OrderTest {

    private Order limit(String price, long qty) {
        return new Order("o1", "AAPL", Side.BUY, OrderType.LIMIT,
                new BigDecimal(price), qty, Instant.now(), 1);
    }

    @Test
    void partialFillReducesRemaining() {
        Order o = limit("150.00", 300);
        o.fill(100);
        assertEquals(200, o.remaining());
        assertFalse(o.isFilled());
    }

    @Test
    void fullFillMarksFilled() {
        Order o = limit("150.00", 100);
        o.fill(100);
        assertTrue(o.isFilled());
    }

    @Test
    void cannotOverfill() {
        Order o = limit("150.00", 100);
        assertThrows(IllegalArgumentException.class, () -> o.fill(101));
    }

    @Test
    void rejectsNonPositiveQuantity() {
        assertThrows(IllegalArgumentException.class, () -> limit("150.00", 0));
    }

    @Test
    void limitOrderNeedsPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                new Order("o2", "AAPL", Side.SELL, OrderType.LIMIT, null, 10, Instant.now(), 2));
    }

    @Test
    void marketOrderMustNotHavePrice() {
        assertThrows(IllegalArgumentException.class, () ->
                new Order("o3", "AAPL", Side.BUY, OrderType.MARKET, new BigDecimal("1"), 10, Instant.now(), 3));
    }

    @Test
    void marketOrderWithoutPriceIsValid() {
        Order o = new Order("o4", "AAPL", Side.BUY, OrderType.MARKET, null, 10, Instant.now(), 4);
        assertNull(o.price());
    }
}