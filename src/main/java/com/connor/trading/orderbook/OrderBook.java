package com.connor.trading.orderbook;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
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

    /** Rests a limit order in the book. Matching comes on Day 11. */
    public void addLimit(Order order) {
        if (order.type() != OrderType.LIMIT) {
            throw new IllegalArgumentException("only limit orders can rest in the book");
        }
        if (!order.symbol().equals(symbol)) {
            throw new IllegalArgumentException("wrong symbol for this book");
        }
        if (byId.containsKey(order.id())) {
            throw new IllegalArgumentException("duplicate order id " + order.id());
        }
        sideOf(order.side())
                .computeIfAbsent(order.price(), p -> new ArrayDeque<>())
                .addLast(order);                 // tail = latest = lowest time priority
        byId.put(order.id(), order);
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
}