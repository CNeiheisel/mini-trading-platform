## Order book design
- One OrderBook per symbol.
- Bids: TreeMap sorted high to low. Asks: TreeMap sorted low to high.
- Each price level holds a FIFO queue of resting orders (price-time priority).
- Trades execute at the resting order's price.
- Prices are BigDecimal; quantities are long (whole shares).
- All changes to a book happen on a single thread (Day 14), so no locks inside the book.

- Bids use a TreeMap with a reverse comparator, so firstKey() is the best (highest) bid.
- Asks use a natural-order TreeMap, so firstKey() is the best (lowest) ask.
- Each price level is an ArrayDeque<Order>: add to the tail, take from the head (FIFO = time priority).
- Empty price levels are removed, so firstKey() is always a real level.

- submit(order) returns the list of Trades it produced. Leftover limit quantity rests; market leftovers are discarded.
- A BUY crosses an ask when buyPrice >= askPrice; a SELL crosses a bid when sellPrice <= bidPrice.
- Trades execute at the RESTING order's price.
- Walk price levels best-first, and within a level take orders from the head of the queue (FIFO).
- Fully filled resting orders are removed from the queue and byId; empty price levels are removed from the map.