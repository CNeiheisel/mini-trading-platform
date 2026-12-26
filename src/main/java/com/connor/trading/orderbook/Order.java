package com.connor.trading.orderbook;

import java.math.BigDecimal;
import java.time.Instant;

public class Order {

    private final String id;
    private final String symbol;
    private final Side side;
    private final OrderType type;
    private final BigDecimal price;        // null for MARKET orders
    private final long quantity;           // original size
    private final Instant timestamp;
    private final long sequence;           // arrival order, breaks ties for time priority
    private long remaining;

    public Order(String id, String symbol, Side side, OrderType type,
                 BigDecimal price, long quantity, Instant timestamp, long sequence) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id required");
        if (symbol == null || symbol.isBlank()) throw new IllegalArgumentException("symbol required");
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be positive");
        if (type == OrderType.LIMIT && (price == null || price.signum() <= 0)) {
            throw new IllegalArgumentException("limit order needs a positive price");
        }
        if (type == OrderType.MARKET && price != null) {
            throw new IllegalArgumentException("market order must not have a price");
        }
        this.id = id;
        this.symbol = symbol;
        this.side = side;
        this.type = type;
        this.price = price;
        this.quantity = quantity;
        this.remaining = quantity;
        this.timestamp = timestamp;
        this.sequence = sequence;
    }

    public void fill(long qty) {
        if (qty <= 0 || qty > remaining) {
            throw new IllegalArgumentException("invalid fill quantity " + qty);
        }
        remaining -= qty;
    }

    public boolean isFilled() { return remaining == 0; }

    public String id() { return id; }
    public String symbol() { return symbol; }
    public Side side() { return side; }
    public OrderType type() { return type; }
    public BigDecimal price() { return price; }
    public long quantity() { return quantity; }
    public long remaining() { return remaining; }
    public Instant timestamp() { return timestamp; }
    public long sequence() { return sequence; }
}