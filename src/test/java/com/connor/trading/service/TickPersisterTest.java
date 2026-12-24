package com.connor.trading.service;

import com.connor.trading.model.Tick;
import com.connor.trading.repository.PriceHistoryRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TickPersisterTest {

    private Tick tick(String s) {
        return new Tick(s, new BigDecimal("10.00"), Instant.now());
    }

    @Test
    @SuppressWarnings("unchecked")
    void flushWritesAllBufferedTicksInOneBatch() {
        PriceHistoryRepository repo = mock(PriceHistoryRepository.class);
        TickPersister persister = new TickPersister(repo);
        persister.enqueue(tick("AAPL"));
        persister.enqueue(tick("MSFT"));

        persister.flush();

        verify(repo, times(1)).saveAll(anyList());
        assertEquals(0, persister.pending());
    }

    @Test
    void flushWithNothingBufferedDoesNotTouchTheDatabase() {
        PriceHistoryRepository repo = mock(PriceHistoryRepository.class);
        new TickPersister(repo).flush();
        verifyNoInteractions(repo);
    }

    @Test
    void failedBatchIsRequeued() {
        PriceHistoryRepository repo = mock(PriceHistoryRepository.class);
        doThrow(new RuntimeException("db down")).when(repo).saveAll(anyList());
        TickPersister persister = new TickPersister(repo);
        persister.enqueue(tick("AAPL"));

        persister.flush();

        assertEquals(1, persister.pending());
    }
}