## Order book design
- One OrderBook per symbol.
- Bids: TreeMap sorted high to low. Asks: TreeMap sorted low to high.
- Each price level holds a FIFO queue of resting orders (price-time priority).
- Trades execute at the resting order's price.
- Prices are BigDecimal; quantities are long (whole shares).
- All changes to a book happen on a single thread (Day 14), so no locks inside the book.