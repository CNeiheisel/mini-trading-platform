package com.connor.trading.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class LatestPriceStoreTest {

    @Test
    void returnsEmptyForUnknownSymbol() {
        assertTrue(new LatestPriceStore().get("AAPL").isEmpty());
    }

    @Test
    void lastWriteWins() {
        LatestPriceStore store = new LatestPriceStore();
        store.update("AAPL", new BigDecimal("150.00"));
        store.update("AAPL", new BigDecimal("151.25"));
        assertEquals(new BigDecimal("151.25"), store.get("AAPL").orElseThrow());
    }
}