package com.connor.trading.orderbook;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class OrderBook {

    private final String symbol;

    // best bid = highest price, so reverse the natural order
    private final TreeMap<BigDecimal, ArrayDeque<Order>> bids =
            new TreeMap<>(Collections.reverseOrder());
    // best ask = lowest price, natural order
    private final TreeMap<BigDecimal, ArrayDeque<Order>> asks = new TreeMap<>();
    private final Map<String, Order> byId = new HashMap<>();

    public OrderBook(String symbol) {
        this.symbol = symbol;
    }

    /** Matches the order against the book, rests any limit leftover, returns the trades. */
    public List<Trade> submit(Order order) {
        if (!order.symbol().equals(symbol)) {
            throw new IllegalArgumentException("wrong symbol for this book");
        }
        if (byId.containsKey(order.id())) {
            throw new IllegalArgumentException("duplicate order id " + order.id());
        }

        List<Trade> trades = new ArrayList<>();
        TreeMap<BigDecimal, ArrayDeque<Order>> opposite = sideOf(order.side().opposite());

        while (!order.isFilled() && !opposite.isEmpty()) {
            Map.Entry<BigDecimal, ArrayDeque<Order>> best = opposite.firstEntry();
            BigDecimal levelPrice = best.getKey();

            if (!crosses(order, levelPrice)) {
                break;                                   // best opposite price is not good enough
            }

            ArrayDeque<Order> queue = best.getValue();
            while (!order.isFilled() && !queue.isEmpty()) {
                Order resting = queue.peekFirst();       // oldest order at this price
                long qty = Math.min(order.remaining(), resting.remaining());

                order.fill(qty);
                resting.fill(qty);

                trades.add(order.side() == Side.BUY
                        ? new Trade(symbol, levelPrice, qty, order.id(), resting.id(), Instant.now())
                        : new Trade(symbol, levelPrice, qty, resting.id(), order.id(), Instant.now()));

                if (resting.isFilled()) {
                    queue.pollFirst();
                    byId.remove(resting.id());
                }
            }
            if (queue.isEmpty()) {
                opposite.remove(levelPrice);             // keep firstKey() meaningful
            }
        }

        // leftover: limit orders rest, market orders are dropped
        if (!order.isFilled() && order.type() == OrderType.LIMIT) {
            rest(order);
        }
        return trades;
    }

    /** Rests a leftover limit order in the book. Called only by submit. */
    private void rest(Order order) {
        if (order.type() != OrderType.LIMIT) {
            throw new IllegalArgumentException("only limit orders can rest in the book");
        }
        sideOf(order.side())
                .computeIfAbsent(order.price(), p -> new ArrayDeque<>())
                .addLast(order);                 // tail = latest = lowest time priority
        byId.put(order.id(), order);
    }

    private boolean crosses(Order incoming, BigDecimal levelPrice) {
        if (incoming.type() == OrderType.MARKET) {
            return true;                                 // market orders take any price
        }
        return incoming.side() == Side.BUY
                ? incoming.price().compareTo(levelPrice) >= 0
                : incoming.price().compareTo(levelPrice) <= 0;
    }

    public Optional<BigDecimal> bestBid() {
        return bids.isEmpty() ? Optional.empty() : Optional.of(bids.firstKey());
    }

    public Optional<BigDecimal> bestAsk() {
        return asks.isEmpty() ? Optional.empty() : Optional.of(asks.firstKey());
    }

    /** best ask minus best bid; empty if either side is empty */
    public Optional<BigDecimal> getSpread() {
        if (bids.isEmpty() || asks.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(asks.firstKey().subtract(bids.firstKey()));
    }

    /** total resting quantity at one price on one side */
    public long quantityAt(Side side, BigDecimal price) {
        ArrayDeque<Order> level = sideOf(side).get(price);
        if (level == null) return 0;
        long total = 0;
        for (Order o : level) total += o.remaining();
        return total;
    }

    public int levels(Side side) {
        return sideOf(side).size();
    }

    public String symbol() {
        return symbol;
    }

    private TreeMap<BigDecimal, ArrayDeque<Order>> sideOf(Side side) {
        return side == Side.BUY ? bids : asks;
    }
        /** Removes a resting order. Returns the order (with its unfilled remainder), or empty if unknown. */
    public Optional<Order> cancel(String orderId) {
        Order order = byId.remove(orderId);
        if (order == null) {
            return Optional.empty();
        }
        TreeMap<BigDecimal, ArrayDeque<Order>> side = sideOf(order.side());
        ArrayDeque<Order> queue = side.get(order.price());
        if (queue != null) {
            queue.remove(order);                 // identity match: Order does not override equals
            if (queue.isEmpty()) {
                side.remove(order.price());      // keep firstKey() meaningful
            }
        }
        return Optional.of(order);
    }

    /** Top N price levels on one side, best price first (Level 2 view). */
    public List<PriceLevel> depth(Side side, int maxLevels) {
        List<PriceLevel> out = new ArrayList<>();
        for (Map.Entry<BigDecimal, ArrayDeque<Order>> e : sideOf(side).entrySet()) {
            if (out.size() >= maxLevels) {
                break;
            }
            long qty = 0;
            for (Order o : e.getValue()) {
                qty += o.remaining();
            }
            out.add(new PriceLevel(e.getKey(), qty, e.getValue().size()));
        }
        return out;
    }
    /** Test helper: throws if the book violates any invariant. */
    void assertInvariants() {
        if (!bids.isEmpty() && !asks.isEmpty()
                && bids.firstKey().compareTo(asks.firstKey()) >= 0) {
            throw new IllegalStateException("crossed book: bid "
                    + bids.firstKey() + " >= ask " + asks.firstKey());
        }
        int restingCount = 0;
        for (TreeMap<BigDecimal, ArrayDeque<Order>> side : List.of(bids, asks)) {
            for (Map.Entry<BigDecimal, ArrayDeque<Order>> e : side.entrySet()) {
                if (e.getValue().isEmpty()) {
                    throw new IllegalStateException("empty level at " + e.getKey());
                }
                for (Order o : e.getValue()) {
                    if (o.isFilled()) {
                        throw new IllegalStateException("filled order still resting: " + o.id());
                    }
                    if (byId.get(o.id()) != o) {
                        throw new IllegalStateException("byId out of sync for " + o.id());
                    }
                    restingCount++;
                }
            }
        }
        if (restingCount != byId.size()) {
            throw new IllegalStateException("byId has " + byId.size()
                    + " entries but " + restingCount + " orders rest");
        }
    }
}