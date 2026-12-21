package com.connor.trading.consumer;

import com.connor.trading.config.KafkaTopicConfig;
import com.connor.trading.model.Tick;
import com.connor.trading.service.LatestPriceStore;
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

    public TickConsumer(LatestPriceStore store) {
        this.store = store;
    }

    @KafkaListener(topics = KafkaTopicConfig.TICKS_TOPIC)
    public void onTick(Tick tick,
                       @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
                       @Header(KafkaHeaders.OFFSET) long offset) {
        store.update(tick.symbol(), tick.price());
        log.info("Tick {} {} (partition {}, offset {})",
                tick.symbol(), tick.price(), partition, offset);
    }
}