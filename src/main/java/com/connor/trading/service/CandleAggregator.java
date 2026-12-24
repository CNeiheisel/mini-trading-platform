package com.connor.trading.service;

import com.connor.trading.model.Candle;
import com.connor.trading.model.Tick;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class CandleAggregator {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    // one in-progress candle per symbol
    private final Map<String, Candle> current = new ConcurrentHashMap<>();
    // finished candles waiting to be stored (Day 8)
    private final List<Candle> completed = new ArrayList<>();

    static Instant windowStartFor(Instant ts) {
        return ts.truncatedTo(ChronoUnit.MINUTES);
    }

    public synchronized void onTick(Tick tick) {
        Instant start = windowStartFor(tick.timestamp());
        Candle existing = current.get(tick.symbol());

        if (existing == null) {
            current.put(tick.symbol(), Candle.start(tick.symbol(), start, tick.price()));
        } else if (start.equals(existing.windowStart())) {
            current.put(tick.symbol(), existing.with(tick.price()));
        } else if (start.isAfter(existing.windowStart())) {
            completed.add(existing);   // window closed
            current.put(tick.symbol(), Candle.start(tick.symbol(), start, tick.price()));
        }
        // else: a late tick from an old window; ignored for now
    }

    public synchronized List<Candle> drainCompleted() {
        List<Candle> out = new ArrayList<>(completed);
        completed.clear();
        return out;
    }

    public Map<String, Candle> currentCandles() {
        return Map.copyOf(current);
    }
}