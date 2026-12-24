package com.connor.trading.service;

import com.connor.trading.model.Tick;
import com.connor.trading.repository.PriceHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

@Component
public class TickPersister {

    private static final Logger log = LoggerFactory.getLogger(TickPersister.class);
    private static final int MAX_BATCH = 5000;

    private final BlockingQueue<Tick> buffer = new LinkedBlockingQueue<>(100_000);
    private final PriceHistoryRepository repository;

    public TickPersister(PriceHistoryRepository repository) {
        this.repository = repository;
    }

    public void enqueue(Tick tick) {
        if (!buffer.offer(tick)) {
            log.warn("Tick buffer full, dropping {}", tick.symbol());
        }
    }

    @Scheduled(fixedDelay = 1000)
    public void flush() {
        List<Tick> batch = new ArrayList<>();
        buffer.drainTo(batch, MAX_BATCH);
        if (batch.isEmpty()) {
            return;
        }
        try {
            repository.saveAll(batch);
            log.debug("Persisted {} ticks", batch.size());
        } catch (Exception e) {
            log.error("Failed to persist {} ticks, re-queueing", batch.size(), e);
            batch.forEach(buffer::offer);
        }
    }

    public int pending() {
        return buffer.size();
    }
}