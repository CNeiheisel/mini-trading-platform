\# Notes



\## Day 1

\- Set up Postgres and Kafka (KRaft mode) with Docker Compose.

\- Learned: images vs containers, volumes, port mapping, advertised listeners.

\- Created a 3-partition topic and produced/consumed messages with the console tools.

\- Git Bash gotcha: prefix docker exec commands with MSYS\_NO\_PATHCONV=1 so /opt paths aren't rewritten.



\## Day 2

\- Created `ticks` topic with 3 partitions; produced keyed messages (key = stock symbol).

\- Same key always went to the same partition, and offsets increase per partition.

\- Two consumers in one group split the partitions; stopping one triggered a rebalance.

\- Used kafka-consumer-groups --describe to see current offset, log end offset, and lag.

\- Why: symbol as the key preserves per-symbol ordering, like per-account ordering in banking.

## Day 3
- Generated Spring Boot project (Maven, Java 21) with Web, Kafka, JPA, Postgres, Flyway, Actuator.
- Flyway owns the schema (V1 creates price_history); Hibernate only validates (ddl-auto: validate).
- Used NUMERIC for prices to avoid floating-point errors.
- Bug: "password authentication failed" because a local Windows Postgres was also on port 5432.
  Found it with `netstat -ano | findstr :5432`; fixed by mapping the container to 5433:5432.
- Second gotcha: changing the port mapping needed `docker compose up -d --force-recreate postgres`.

## Day 4
- Declared `market.ticks` topic (3 partitions) as a bean; TickProducer publishes random-walk ticks every 500 ms, keyed by symbol.
- Used BigDecimal for prices; send is async with a completion callback.
- Bug: ClassNotFoundException for Jackson 2 classes. Spring Boot 4 uses Jackson 3, so switched to JacksonJsonSerializer.
- Verified each symbol stays in one partition (AAPL/MSFT/GOOG on 0, TSLA/AMZN on 2); partition 1 empty due to key skew.

## Day 5
- Market concept: bid, ask, spread, quote vs. trade. My ticks are last-trade prices only, so no spread until the order book.
- TickConsumer (@KafkaListener, group tick-consumers) updates LatestPriceStore (ConcurrentHashMap).
- Config: JacksonJsonDeserializer with trusted packages and a default type.
- Bug: "No group.id found in consumer config" caused by YAML nesting of the consumer block.
- Verified lag stays near 0 and a restart resumes from committed offsets.

## Day 6
- TickPersister buffers ticks in a bounded queue; a scheduled task batch-inserts into price_history every second.
- Tradeoff: offset commits before the DB write, so a crash can lose ~1s of history (acceptable here; orders will need stronger guarantees).
- REST: GET /prices/{symbol} (404 if unknown), /history with a capped limit.
- Tests: store, persister (Mockito), controller (standalone MockMvc).

## Day 7
- Market concept: OHLC = open/high/low/close of a time window; candle body = open to close, wicks = high/low; volume = shares traded (I use tick count for now).
- Candle record is immutable; with(price) returns a new candle.
- CandleAggregator: one in-progress candle per symbol, windows snapped with truncatedTo(MINUTES), uses tick event time.
- Late ticks ignored (real systems use watermarks/allowed lateness).
- Tests cover OHLC math, window rollover, symbol independence, late ticks.

## Day 8
- Flyway V2 creates the `candles` table with a composite primary key (symbol, window_start): one candle per symbol per minute.
- CandleRepository upserts with ON CONFLICT DO UPDATE, so saving the same candle twice is safe (idempotent).
- CandleFlusher drains completed candles every 5s and batch-saves them. Weakness: a failed save loses them,
  unlike TickPersister, which re-queues.
- GET /candles/{symbol} returns the live in-progress candle first, then stored candles, newest first (limit capped at 200).
- Bug: port 8080 was already in use, so spring-boot:run failed while an OLD copy kept serving old code.
  Fix: netstat -ano | findstr :8080, then taskkill. Habit: check the port before every run.
- Bug: /candles returned 404 because TickConsumer never called candles.onTick(tick). The field and constructor
  compiled fine, so nothing flagged it. Found it with grep.
  Lesson: wiring a dependency is not the same as using it. A test that pushes a tick through the consumer would have caught it.
- Design note: an empty result isn't an error, so "no candles yet" should return [] rather than 404.

## Day 9
- Market concepts: order book (bids high-to-low, asks low-to-high), limit vs market orders, crossing,
  price-time priority, partial fills, slippage. Trades execute at the resting order's price.
- Design: one book per symbol, TreeMap per side, FIFO queue per price level, single-threaded access (Day 14).
- Order validates in the constructor; only `remaining` is mutable; `sequence` breaks time-priority ties.
- Trade is an immutable record. Prices BigDecimal, quantities long.

## Day 10
- OrderBook: bids TreeMap (reverse order), asks TreeMap (natural), ArrayDeque FIFO per price level, byId index.
- firstKey() gives best bid/ask in O(log n); getSpread() = best ask - best bid (empty if a side is empty).
- TreeMap uses compareTo, so 150.0 and 150.00 share a level (HashMap would split them).
- Single-threaded by design; no locks inside the book.
- Matching (crossing orders) comes Day 11, so crossed books are possible for now.

## Day 11
- submit(order): walk opposite levels best-first, FIFO within a level, trade at the resting price.
- qty = min(incoming remaining, resting remaining) handles partial fills on both sides.
- Filled resting orders leave the queue and byId; empty levels are removed from the TreeMap.
- Limit leftovers rest; market leftovers are discarded.
- Book can no longer be crossed after submit.

## Day 12
- Order types: market (certain fill, uncertain price), limit (certain price, uncertain fill), stop/stop-limit (triggered).
  Time in force: day, GTC, IOC, FOK. My market-order leftover behaves like IOC.
- Depth of book: Level 1 = best bid/ask; Level 2 = several levels with quantity. Liquidity = how easily you trade without moving price.
- OrderBook.cancel(id): O(1) lookup via byId, O(n) removal within one level (ArrayDeque.remove); removes empty levels.
  Real engines use a linked list with node pointers for O(1).
- OrderBook.depth(side, n) returns PriceLevel(price, quantity, orders), best first.
- Tests: cancel after partial fill, queue order preserved after a middle cancel, canceled order can't match.

## Day 13
- Added OrderBook.assertInvariants(): never crossed, no empty levels, no filled orders resting, byId matches resting orders.
- EdgeCaseTest: empty-book market order, exact fill, equal price crosses, 1 cent below doesn't, multi-level sweep,
  FIFO across several orders, partially filled resting order keeps its queue position, price improvement for the aggressor.
- Known boundary: the book only tracks resting orders, so id uniqueness over time is enforced elsewhere (idempotency keys, Day 18).
- RandomizedBookTest: 5000 random submits/cancels with a fixed seed, invariants checked after every step (property-based testing).

## Day 14
- Market concepts: market makers quote both sides and earn the spread; matching engines promise fairness and determinism;
  latency decides who gets picked off and queue position.
- MatchingEngine: one OrderBook per symbol (ConcurrentHashMap.computeIfAbsent), each owned by a single-thread executor.
  All operations, including reads, run on the book's thread, so the book needs no locks (thread confinement).
- Sequence numbers come from an AtomicLong. Limit: assigning before queueing can misorder arrivals; fix by assigning inside the task.
- Limit: unbounded executor queue, so no backpressure yet.
- Errors from the book thread arrive as ExecutionException with the original cause.