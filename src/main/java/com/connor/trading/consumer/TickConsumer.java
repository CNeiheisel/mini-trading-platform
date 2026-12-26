package com.connor.trading.consumer;

import com.connor.trading.config.KafkaTopicConfig;
import com.connor.trading.model.Tick;
import com.connor.trading.service.LatestPriceStore;
import com.connor.trading.service.TickPersister;
import com.connor.trading.service.CandleAggregator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class TickConsumer {

    private static final Logger log = LoggerFactory.getLogger(TickConsumer.class);

    private final LatestPriceStore store;
    private final TickPersister persister;
    private final CandleAggregator candles;

    public TickConsumer(LatestPriceStore store, TickPersister persister, CandleAggregator candles) {
    this.store = store;
    this.persister = persister;
    this.candles = candles;
    }

    @KafkaListener(topics = KafkaTopicConfig.TICKS_TOPIC)
    public void onTick(Tick tick,
                   @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
                   @Header(KafkaHeaders.OFFSET) long offset) {
    store.update(tick.symbol(), tick.price());
    persister.enqueue(tick);
    candles.onTick(tick);
    log.debug("Tick {} {} (partition {}, offset {})",
            tick.symbol(), tick.price(), partition, offset);
    }
}