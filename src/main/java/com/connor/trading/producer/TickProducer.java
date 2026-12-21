package com.connor.trading.producer;

import com.connor.trading.config.KafkaTopicConfig;
import com.connor.trading.model.Tick;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class TickProducer {

    private static final Logger log = LoggerFactory.getLogger(TickProducer.class);

    private static final List<String> SYMBOLS = List.of("AAPL", "MSFT", "GOOG", "TSLA", "AMZN");

    private final KafkaTemplate<String, Tick> kafkaTemplate;
    private final Map<String, BigDecimal> lastPrices = new ConcurrentHashMap<>();

    public TickProducer(KafkaTemplate<String, Tick> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
        lastPrices.put("AAPL", new BigDecimal("150.00"));
        lastPrices.put("MSFT", new BigDecimal("310.00"));
        lastPrices.put("GOOG", new BigDecimal("140.00"));
        lastPrices.put("TSLA", new BigDecimal("250.00"));
        lastPrices.put("AMZN", new BigDecimal("130.00"));
    }

    @Scheduled(fixedRate = 500)
    public void publishTick() {
        String symbol = SYMBOLS.get(ThreadLocalRandom.current().nextInt(SYMBOLS.size()));

        // random walk: move the price by up to +/- 0.50%
        double pct = ThreadLocalRandom.current().nextDouble(-0.005, 0.005);
        BigDecimal next = lastPrices.get(symbol)
                .multiply(BigDecimal.valueOf(1 + pct))
                .setScale(2, RoundingMode.HALF_UP);
        lastPrices.put(symbol, next);

        Tick tick = new Tick(symbol, next, Instant.now());

        kafkaTemplate.send(KafkaTopicConfig.TICKS_TOPIC, symbol, tick)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to send tick for {}", symbol, ex);
                    } else {
                        log.debug("Sent {} -> partition {} offset {}",
                                symbol,
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}