package com.connor.trading.service;

import com.connor.trading.model.Candle;
import com.connor.trading.repository.CandleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CandleFlusher {

    private static final Logger log = LoggerFactory.getLogger(CandleFlusher.class);

    private final CandleAggregator aggregator;
    private final CandleRepository repository;

    public CandleFlusher(CandleAggregator aggregator, CandleRepository repository) {
        this.aggregator = aggregator;
        this.repository = repository;
    }

    @Scheduled(fixedDelay = 5000)
    public void flush() {
        List<Candle> done = aggregator.drainCompleted();
        if (done.isEmpty()) {
            return;
        }
        try {
            repository.saveAll(done);
            log.info("Saved {} completed candles", done.size());
        } catch (Exception e) {
            log.error("Failed to save {} candles; they will be lost", done.size(), e);
        }
    }
}