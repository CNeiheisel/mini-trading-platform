package com.connor.trading.orderbook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MatchingTest {

    private OrderBook book;
    private long seq;

    @BeforeEach
    void setUp() { book = new OrderBook("AAPL"); seq = 0; }

    private Order limit(String id, Side side, String price, long qty) {
        return new Order(id, "AAPL", side, OrderType.LIMIT, new BigDecimal(price), qty, Instant.now(), ++seq);
    }

    private Order market(String id, Side side, long qty) {
        return new Order(id, "AAPL", side, OrderType.MARKET, null, qty, Instant.now(), ++seq);
    }

    private void assertPrice(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }

    @Test
    void nonCrossingOrdersRest() {
        assertTrue(book.submit(limit("b1", Side.BUY, "149.95", 100)).isEmpty());
        assertTrue(book.submit(limit("s1", Side.SELL, "150.05", 100)).isEmpty());
        assertPrice("0.10", book.getSpread().orElseThrow());
    }

    @Test
    void crossingTradesAtRestingPrice() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        List<Trade> trades = book.submit(limit("b1", Side.BUY, "150.10", 100));
        assertEquals(1, trades.size());
        assertPrice("150.05", trades.get(0).price());
        assertEquals("b1", trades.get(0).buyOrderId());
        assertEquals("s1", trades.get(0).sellOrderId());
        assertTrue(book.bestAsk().isEmpty());
    }

    @Test
    void partialFillLeavesRemainderResting() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        List<Trade> trades = book.submit(limit("b1", Side.BUY, "150.05", 300));
        assertEquals(100, trades.get(0).quantity());
        assertEquals(200, book.quantityAt(Side.BUY, new BigDecimal("150.05")));
        assertTrue(book.bestAsk().isEmpty());
    }

    @Test
    void walksMultipleLevelsBestFirst() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("s2", Side.SELL, "150.10", 300));
        List<Trade> trades = book.submit(limit("b1", Side.BUY, "150.10", 300));
        assertEquals(2, trades.size());
        assertPrice("150.05", trades.get(0).price());
        assertEquals(100, trades.get(0).quantity());
        assertPrice("150.10", trades.get(1).price());
        assertEquals(200, trades.get(1).quantity());
        assertEquals(100, book.quantityAt(Side.SELL, new BigDecimal("150.10")));
    }

    @Test
    void timePriorityWithinALevel() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("s2", Side.SELL, "150.05", 100));
        List<Trade> trades = book.submit(limit("b1", Side.BUY, "150.05", 100));
        assertEquals("s1", trades.get(0).sellOrderId());   // first in, first filled
    }

    @Test
    void marketOrderTakesLiquidityAndDiscardsLeftover() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        List<Trade> trades = book.submit(market("m1", Side.BUY, 500));
        assertEquals(100, trades.get(0).quantity());
        assertTrue(book.bestBid().isEmpty());              // leftover not rested
    }

    @Test
    void sellCrossesBids() {
        book.submit(limit("b1", Side.BUY, "149.95", 100));
        List<Trade> trades = book.submit(limit("s1", Side.SELL, "149.90", 100));
        assertPrice("149.95", trades.get(0).price());      // resting bid's price
        assertEquals("b1", trades.get(0).buyOrderId());
    }

    @Test
    void limitThatDoesNotReachDoesNotTrade() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        assertTrue(book.submit(limit("b1", Side.BUY, "150.00", 100)).isEmpty());
    }
}