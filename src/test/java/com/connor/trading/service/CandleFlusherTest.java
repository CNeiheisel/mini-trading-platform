package com.connor.trading.service;

import com.connor.trading.model.Tick;
import com.connor.trading.repository.CandleRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class CandleFlusherTest {

    private Tick tick(String price, String time) {
        return new Tick("AAPL", new BigDecimal(price), Instant.parse(time));
    }

    @Test
    void savesCompletedCandlesOnce() {
        CandleAggregator agg = new CandleAggregator();
        CandleRepository repo = mock(CandleRepository.class);
        CandleFlusher flusher = new CandleFlusher(agg, repo);

        agg.onTick(tick("100", "2026-01-05T10:00:30Z"));
        agg.onTick(tick("105", "2026-01-05T10:01:10Z"));   // closes the 10:00 candle

        flusher.flush();
        flusher.flush();                                   // nothing new

        verify(repo, times(1)).saveAll(anyList());
    }

    @Test
    void doesNothingWhenNoCandleIsComplete() {
        CandleAggregator agg = new CandleAggregator();
        CandleRepository repo = mock(CandleRepository.class);
        agg.onTick(tick("100", "2026-01-05T10:00:30Z"));

        new CandleFlusher(agg, repo).flush();

        verifyNoInteractions(repo);
    }
}