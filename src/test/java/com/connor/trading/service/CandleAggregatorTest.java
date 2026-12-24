package com.connor.trading.service;

import com.connor.trading.model.Candle;
import com.connor.trading.model.Tick;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CandleAggregatorTest {

    private Tick tick(String symbol, String price, String time) {
        return new Tick(symbol, new BigDecimal(price), Instant.parse(time));
    }

    @Test
    void buildsOhlcWithinOneWindow() {
        CandleAggregator agg = new CandleAggregator();
        agg.onTick(tick("AAPL", "100", "2026-01-05T10:00:05Z"));
        agg.onTick(tick("AAPL", "103", "2026-01-05T10:00:20Z"));
        agg.onTick(tick("AAPL", "98",  "2026-01-05T10:00:40Z"));
        agg.onTick(tick("AAPL", "101", "2026-01-05T10:00:55Z"));

        Candle c = agg.currentCandles().get("AAPL");
        assertEquals(new BigDecimal("100"), c.open());
        assertEquals(new BigDecimal("103"), c.high());
        assertEquals(new BigDecimal("98"), c.low());
        assertEquals(new BigDecimal("101"), c.close());
        assertEquals(4, c.tickCount());
    }

    @Test
    void newWindowClosesThePreviousCandle() {
        CandleAggregator agg = new CandleAggregator();
        agg.onTick(tick("AAPL", "100", "2026-01-05T10:00:30Z"));
        agg.onTick(tick("AAPL", "105", "2026-01-05T10:01:02Z"));

        List<Candle> done = agg.drainCompleted();
        assertEquals(1, done.size());
        assertEquals(new BigDecimal("100"), done.get(0).close());
        assertEquals(new BigDecimal("105"), agg.currentCandles().get("AAPL").open());
        assertTrue(agg.drainCompleted().isEmpty());
    }

    @Test
    void symbolsAreIndependent() {
        CandleAggregator agg = new CandleAggregator();
        agg.onTick(tick("AAPL", "100", "2026-01-05T10:00:05Z"));
        agg.onTick(tick("MSFT", "300", "2026-01-05T10:00:06Z"));
        assertEquals(2, agg.currentCandles().size());
    }

    @Test
    void lateTickIsIgnored() {
        CandleAggregator agg = new CandleAggregator();
        agg.onTick(tick("AAPL", "100", "2026-01-05T10:01:05Z"));
        agg.onTick(tick("AAPL", "999", "2026-01-05T10:00:50Z"));
        assertEquals(new BigDecimal("100"), agg.currentCandles().get("AAPL").high());
    }
}