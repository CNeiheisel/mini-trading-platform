package com.connor.trading.orderbook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CancelAndDepthTest {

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

    @Test
    void cancelRemovesRestingOrder() {
        book.submit(limit("b1", Side.BUY, "149.95", 100));
        book.submit(limit("b2", Side.BUY, "149.95", 200));
        assertTrue(book.cancel("b1").isPresent());
        assertEquals(200, book.quantityAt(Side.BUY, new BigDecimal("149.95")));
    }

    @Test
    void cancellingLastOrderAtALevelRemovesTheLevel() {
        book.submit(limit("b1", Side.BUY, "149.95", 100));
        book.cancel("b1");
        assertEquals(0, book.levels(Side.BUY));
        assertTrue(book.bestBid().isEmpty());
    }

    @Test
    void cancelUnknownIdReturnsEmpty() {
        assertTrue(book.cancel("nope").isEmpty());
    }

    @Test
    void cancelTwiceSecondIsEmpty() {
        book.submit(limit("b1", Side.BUY, "149.95", 100));
        assertTrue(book.cancel("b1").isPresent());
        assertTrue(book.cancel("b1").isEmpty());
    }

    @Test
    void cancelAfterPartialFillCancelsOnlyTheRemainder() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("b1", Side.BUY, "150.05", 300));      // fills 100, rests 200
        Order canceled = book.cancel("b1").orElseThrow();
        assertEquals(200, canceled.remaining());
        assertTrue(book.bestBid().isEmpty());
    }

    @Test
    void cancelKeepsQueueOrderForOthers() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("s2", Side.SELL, "150.05", 100));
        book.submit(limit("s3", Side.SELL, "150.05", 100));
        book.cancel("s2");
        List<Trade> trades = book.submit(limit("b1", Side.BUY, "150.05", 200));
        assertEquals("s1", trades.get(0).sellOrderId());
        assertEquals("s3", trades.get(1).sellOrderId());
    }

    @Test
    void canceledOrderCannotBeMatched() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.cancel("s1");
        assertTrue(book.submit(limit("b1", Side.BUY, "150.05", 100)).isEmpty());
    }

    @Test
    void depthAggregatesQuantityAndOrderCount() {
        book.submit(limit("b1", Side.BUY, "149.95", 200));
        book.submit(limit("b2", Side.BUY, "149.95", 300));
        book.submit(limit("b3", Side.BUY, "149.90", 500));
        List<PriceLevel> d = book.depth(Side.BUY, 5);
        assertEquals(2, d.size());
        assertEquals(0, new BigDecimal("149.95").compareTo(d.get(0).price()));   // best first
        assertEquals(500, d.get(0).quantity());
        assertEquals(2, d.get(0).orders());
        assertEquals(500, d.get(1).quantity());
    }

    @Test
    void depthSortsAsksLowestFirstAndLimitsLevels() {
        book.submit(limit("s1", Side.SELL, "150.20", 100));
        book.submit(limit("s2", Side.SELL, "150.05", 100));
        book.submit(limit("s3", Side.SELL, "150.10", 100));
        List<PriceLevel> d = book.depth(Side.SELL, 2);
        assertEquals(2, d.size());
        assertEquals(0, new BigDecimal("150.05").compareTo(d.get(0).price()));
        assertEquals(0, new BigDecimal("150.10").compareTo(d.get(1).price()));
    }

    @Test
    void marketOrderLeftoverIsVisibleViaRemaining() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        Order m = market("m1", Side.BUY, 500);
        List<Trade> trades = book.submit(m);
        assertEquals(100, trades.get(0).quantity());
        assertEquals(400, m.remaining());            // unfilled part was discarded, not rested
        assertTrue(book.bestBid().isEmpty());
    }
}