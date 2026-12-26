package com.connor.trading.api;

import com.connor.trading.model.Candle;
import com.connor.trading.repository.CandleRepository;
import com.connor.trading.service.CandleAggregator;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/candles")
public class CandleController {

    private final CandleRepository repository;
    private final CandleAggregator aggregator;

    public CandleController(CandleRepository repository, CandleAggregator aggregator) {
        this.repository = repository;
        this.aggregator = aggregator;
    }

    @GetMapping("/{symbol}")
    public List<Candle> recent(@PathVariable String symbol,
                               @RequestParam(defaultValue = "10") int limit) {
        String key = symbol.toUpperCase();
        int capped = Math.max(1, Math.min(limit, 200));

        List<Candle> result = new ArrayList<>();
        Candle live = aggregator.currentCandles().get(key);
        if (live != null) {
            result.add(live);                       // in-progress candle first
        }
        result.addAll(repository.findRecent(key, capped));

        if (result.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No candles for " + key);
        }
        return result;
    }
}