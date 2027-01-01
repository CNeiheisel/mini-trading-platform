package com.connor.trading.orderbook;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public class MatchingEngine {

    /** One book plus the single thread that owns it. */
    private static final class Shard {
        final OrderBook book;
        final ExecutorService executor;

        Shard(String symbol) {
            this.book = new OrderBook(symbol);
            this.executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "book-" + symbol);
                t.setDaemon(true);
                return t;
            });
        }
    }

    private final ConcurrentHashMap<String, Shard> shards = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    private Shard shard(String symbol) {
        return shards.computeIfAbsent(symbol, Shard::new);
    }

    /** Next arrival number. Atomic, so concurrent callers never get the same value. */
    public long nextSequence() {
        return sequence.incrementAndGet();
    }

    /** Runs on the symbol's own thread; the future completes with the trades. */
    public CompletableFuture<List<Trade>> submit(Order order) {
        return CompletableFuture.supplyAsync(
                () -> shard(order.symbol()).book.submit(order),
                shard(order.symbol()).executor);
    }

    public CompletableFuture<Optional<Order>> cancel(String symbol, String orderId) {
        return CompletableFuture.supplyAsync(
                () -> shard(symbol).book.cancel(orderId),
                shard(symbol).executor);
    }

    public CompletableFuture<List<PriceLevel>> depth(String symbol, Side side, int levels) {
        return CompletableFuture.supplyAsync(
                () -> shard(symbol).book.depth(side, levels),
                shard(symbol).executor);
    }

    public CompletableFuture<Optional<java.math.BigDecimal>> spread(String symbol) {
        return CompletableFuture.supplyAsync(
                () -> shard(symbol).book.getSpread(),
                shard(symbol).executor);
    }

    public void shutdown() {
        shards.values().forEach(s -> s.executor.shutdown());
    }
}