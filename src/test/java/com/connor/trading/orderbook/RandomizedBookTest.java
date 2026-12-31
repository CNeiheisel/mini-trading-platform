package com.connor.trading.orderbook;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RandomizedBookTest {

    @Test
    void randomOrdersNeverBreakInvariants() {
        Random rnd = new Random(42);                 // fixed seed: failures are reproducible
        OrderBook book = new OrderBook("AAPL");
        List<String> liveIds = new ArrayList<>();
        long seq = 0;
        long submitted = 0;
        long tradedQty = 0;

        for (int i = 0; i < 5000; i++) {
            if (!liveIds.isEmpty() && rnd.nextInt(5) == 0) {
                String id = liveIds.remove(rnd.nextInt(liveIds.size()));
                book.cancel(id);                     // may be empty if already filled; that's fine
            } else {
                Side side = rnd.nextBoolean() ? Side.BUY : Side.SELL;
                long qty = 1 + rnd.nextInt(200);
                boolean isMarket = rnd.nextInt(10) == 0;
                String id = "o" + (++seq);
                BigDecimal price = isMarket ? null
                        : new BigDecimal("100.00").add(BigDecimal.valueOf(rnd.nextInt(41) - 20, 2));
                Order o = new Order(id, "AAPL", side,
                        isMarket ? OrderType.MARKET : OrderType.LIMIT,
                        price, qty, Instant.now(), seq);

                List<Trade> trades = book.submit(o);
                submitted += qty;
                long filled = trades.stream().mapToLong(Trade::quantity).sum();
                tradedQty += filled;
                assertEquals(qty - filled, o.remaining());    // conservation for this order
                if (!isMarket) liveIds.add(id);
            }
            book.assertInvariants();
        }
        // every trade has two sides, so total filled quantity across orders is 2 x traded
        // (checked indirectly above; here we just make sure the run did real work)
        org.junit.jupiter.api.Assertions.assertTrue(tradedQty > 0);
    }
}