package com.connor.trading.orderbook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class OrderBookTest {

    private OrderBook book;
    private long seq;

    @BeforeEach
    void setUp() {
        book = new OrderBook("AAPL");
        seq = 0;
    }

    private Order limit(String id, Side side, String price, long qty) {
        return new Order(id, "AAPL", side, OrderType.LIMIT,
                new BigDecimal(price), qty, Instant.now(), ++seq);
    }

    @Test
    void emptyBookHasNoBestPricesOrSpread() {
        assertTrue(book.bestBid().isEmpty());
        assertTrue(book.bestAsk().isEmpty());
        assertTrue(book.getSpread().isEmpty());
    }

    @Test
    void bestBidIsHighestBuyPrice() {
        book.addLimit(limit("b1", Side.BUY, "149.80", 100));
        book.addLimit(limit("b2", Side.BUY, "149.95", 200));
        book.addLimit(limit("b3", Side.BUY, "149.90", 500));
        assertEquals(0, new BigDecimal("149.95").compareTo(book.bestBid().orElseThrow()));
    }

    @Test
    void bestAskIsLowestSellPrice() {
        book.addLimit(limit("s1", Side.SELL, "150.20", 100));
        book.addLimit(limit("s2", Side.SELL, "150.05", 100));
        book.addLimit(limit("s3", Side.SELL, "150.10", 300));
        assertEquals(0, new BigDecimal("150.05").compareTo(book.bestAsk().orElseThrow()));
    }

    @Test
    void spreadIsBestAskMinusBestBid() {
        book.addLimit(limit("b1", Side.BUY, "149.95", 200));
        book.addLimit(limit("s1", Side.SELL, "150.05", 100));
        assertEquals(0, new BigDecimal("0.10").compareTo(book.getSpread().orElseThrow()));
    }

    @Test
    void spreadIsEmptyWithOnlyOneSide() {
        book.addLimit(limit("b1", Side.BUY, "149.95", 200));
        assertTrue(book.getSpread().isEmpty());
    }

    @Test
    void sameLevelQuantitiesAdd() {
        book.addLimit(limit("b1", Side.BUY, "149.95", 200));
        book.addLimit(limit("b2", Side.BUY, "149.95", 300));
        assertEquals(500, book.quantityAt(Side.BUY, new BigDecimal("149.95")));
        assertEquals(1, book.levels(Side.BUY));
    }

    @Test
    void equalPricesWithDifferentScaleShareOneLevel() {
        book.addLimit(limit("b1", Side.BUY, "150.0", 100));
        book.addLimit(limit("b2", Side.BUY, "150.00", 100));
        assertEquals(1, book.levels(Side.BUY));
    }

    @Test
    void rejectsDuplicateOrderId() {
        book.addLimit(limit("b1", Side.BUY, "149.95", 200));
        assertThrows(IllegalArgumentException.class,
                () -> book.addLimit(limit("b1", Side.BUY, "149.90", 100)));
    }

    @Test
    void rejectsMarketOrdersAndWrongSymbol() {
        Order market = new Order("m1", "AAPL", Side.BUY, OrderType.MARKET,
                null, 10, Instant.now(), ++seq);
        assertThrows(IllegalArgumentException.class, () -> book.addLimit(market));

        Order other = new Order("x1", "MSFT", Side.BUY, OrderType.LIMIT,
                new BigDecimal("300"), 10, Instant.now(), ++seq);
        assertThrows(IllegalArgumentException.class, () -> book.addLimit(other));
    }
}