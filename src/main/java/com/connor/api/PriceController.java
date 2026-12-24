package com.connor.trading.api;

import com.connor.trading.model.Tick;
import com.connor.trading.repository.PriceHistoryRepository;
import com.connor.trading.service.LatestPriceStore;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/prices")
public class PriceController {

    public record PriceResponse(String symbol, BigDecimal price) {}

    private final LatestPriceStore store;
    private final PriceHistoryRepository repository;

    public PriceController(LatestPriceStore store, PriceHistoryRepository repository) {
        this.store = store;
        this.repository = repository;
    }

    @GetMapping
    public Map<String, BigDecimal> all() {
        return store.snapshot();
    }

    @GetMapping("/{symbol}")
    public PriceResponse latest(@PathVariable String symbol) {
        String key = symbol.toUpperCase();
        BigDecimal price = store.get(key).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No price for " + key));
        return new PriceResponse(key, price);
    }

    @GetMapping("/{symbol}/history")
    public List<Tick> history(@PathVariable String symbol,
                              @RequestParam(defaultValue = "20") int limit) {
        int capped = Math.max(1, Math.min(limit, 500));
        return repository.findRecent(symbol.toUpperCase(), capped);
    }
}