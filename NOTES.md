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

