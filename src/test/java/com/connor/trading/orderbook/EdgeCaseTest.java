package com.connor.trading.orderbook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EdgeCaseTest {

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
    void marketOrderOnEmptyBookDoesNothing() {
        Order m = market("m1", Side.BUY, 100);
        assertTrue(book.submit(m).isEmpty());
        assertEquals(100, m.remaining());
        book.assertInvariants();
    }

    @Test
    void exactFillRemovesLevelAndOrder() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("b1", Side.BUY, "150.05", 100));
        assertEquals(0, book.levels(Side.SELL));
        assertEquals(0, book.levels(Side.BUY));
        assertTrue(book.cancel("s1").isEmpty());     // already gone from byId
        book.assertInvariants();
    }

    @Test
    void equalPriceCrosses() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        assertEquals(1, book.submit(limit("b1", Side.BUY, "150.05", 100)).size());
    }

    @Test
    void onePennyBelowDoesNotCross() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        assertTrue(book.submit(limit("b1", Side.BUY, "150.04", 100)).isEmpty());
        book.assertInvariants();
    }

    @Test
    void oneIncomingOrderSweepsManyLevels() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("s2", Side.SELL, "150.10", 100));
        book.submit(limit("s3", Side.SELL, "150.15", 100));
        List<Trade> trades = book.submit(market("m1", Side.BUY, 250));
        assertEquals(3, trades.size());
        assertEquals(250, trades.stream().mapToLong(Trade::quantity).sum());
        assertEquals(50, book.quantityAt(Side.SELL, new BigDecimal("150.15")));
        book.assertInvariants();
    }

    @Test
    void incomingOrderFillsSeveralOrdersAtOneLevelInOrder() {
        book.submit(limit("s1", Side.SELL, "150.05", 50));
        book.submit(limit("s2", Side.SELL, "150.05", 50));
        book.submit(limit("s3", Side.SELL, "150.05", 50));
        List<Trade> trades = book.submit(limit("b1", Side.BUY, "150.05", 120));
        assertEquals(List.of("s1", "s2", "s3"),
                trades.stream().map(Trade::sellOrderId).toList());
        assertEquals(30, book.quantityAt(Side.SELL, new BigDecimal("150.05")));
    }

    @Test
    void partiallyFilledRestingOrderKeepsItsQueuePosition() {
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("s2", Side.SELL, "150.05", 100));
        book.submit(limit("b1", Side.BUY, "150.05", 40));      // s1 now has 60 left
        List<Trade> trades = book.submit(limit("b2", Side.BUY, "150.05", 70));
        assertEquals("s1", trades.get(0).sellOrderId());       // still first in line
        assertEquals(60, trades.get(0).quantity());
        assertEquals("s2", trades.get(1).sellOrderId());
        assertEquals(10, trades.get(1).quantity());
    }

    @Test
    void sellerGetsBidPriceNotTheirOwnLimit() {
        book.submit(limit("b1", Side.BUY, "150.20", 100));
        List<Trade> trades = book.submit(limit("s1", Side.SELL, "150.00", 100));
        assertEquals(0, new BigDecimal("150.20").compareTo(trades.get(0).price()));
    }

    @Test
    void tradeQuantitiesNeverExceedEitherOrder() {
        book.submit(limit("s1", Side.SELL, "150.05", 30));
        Order b = limit("b1", Side.BUY, "150.05", 100);
        List<Trade> trades = book.submit(b);
        assertEquals(30, trades.get(0).quantity());
        assertEquals(70, b.remaining());
        assertEquals(70, book.quantityAt(Side.BUY, new BigDecimal("150.05")));
        book.assertInvariants();
    }

    @Test
    void reusingAFilledOrderIdIsAllowed() {
        // filled orders leave byId, so the id is free again (the API layer will enforce uniqueness via idempotency keys)
        book.submit(limit("s1", Side.SELL, "150.05", 100));
        book.submit(limit("b1", Side.BUY, "150.05", 100));
        assertDoesNotThrow(() -> book.submit(limit("s1", Side.SELL, "151.00", 10)));
    }
}