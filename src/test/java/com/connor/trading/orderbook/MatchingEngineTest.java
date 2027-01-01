package com.connor.trading.orderbook;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class MatchingEngineTest {

    private MatchingEngine engine;

    @BeforeEach
    void setUp() { engine = new MatchingEngine(); }

    @AfterEach
    void tearDown() { engine.shutdown(); }

    private Order limit(String id, String symbol, Side side, String price, long qty) {
        return new Order(id, symbol, side, OrderType.LIMIT, new BigDecimal(price),
                qty, Instant.now(), engine.nextSequence());
    }

    private <T> T await(java.util.concurrent.CompletableFuture<T> f) throws Exception {
        return f.get(5, TimeUnit.SECONDS);
    }

    @Test
    void ordersMatchThroughTheEngine() throws Exception {
        await(engine.submit(limit("s1", "AAPL", Side.SELL, "150.05", 100)));
        List<Trade> trades = await(engine.submit(limit("b1", "AAPL", Side.BUY, "150.05", 100)));
        assertEquals(1, trades.size());
        assertEquals(100, trades.get(0).quantity());
    }

    @Test
    void symbolsHaveSeparateBooks() throws Exception {
        await(engine.submit(limit("s1", "AAPL", Side.SELL, "150.05", 100)));
        List<Trade> trades = await(engine.submit(limit("b1", "MSFT", Side.BUY, "150.05", 100)));
        assertTrue(trades.isEmpty());                    // MSFT book has no asks
    }

    @Test
    void cancelAndDepthRunOnTheBookThread() throws Exception {
        await(engine.submit(limit("b1", "AAPL", Side.BUY, "149.95", 100)));
        assertEquals(1, await(engine.depth("AAPL", Side.BUY, 5)).size());
        assertTrue(await(engine.cancel("AAPL", "b1")).isPresent());
        assertTrue(await(engine.depth("AAPL", Side.BUY, 5)).isEmpty());
    }

    @Test
    void sequenceNumbersAreUnique() {
        long a = engine.nextSequence();
        long b = engine.nextSequence();
        assertNotEquals(a, b);
    }

    @Test
    void duplicateIdFailsTheFuture() {
        var f1 = engine.submit(limit("b1", "AAPL", Side.BUY, "149.95", 100));
        var f2 = engine.submit(limit("b1", "AAPL", Side.BUY, "149.90", 100));
        assertDoesNotThrow(() -> await(f1));
        var ex = assertThrows(java.util.concurrent.ExecutionException.class, () -> await(f2));
        assertInstanceOf(IllegalArgumentException.class, ex.getCause());
    }
}