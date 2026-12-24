package com.connor.trading.api;

import com.connor.trading.repository.PriceHistoryRepository;
import com.connor.trading.service.LatestPriceStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PriceControllerTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LatestPriceStore store = new LatestPriceStore();
        store.update("AAPL", new BigDecimal("150.25"));
        mvc = MockMvcBuilders
                .standaloneSetup(new PriceController(store, mock(PriceHistoryRepository.class)))
                .build();
    }

    @Test
    void returnsLatestPrice() throws Exception {
        mvc.perform(get("/prices/aapl"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("AAPL"))
                .andExpect(jsonPath("$.price").value(150.25));
    }

    @Test
    void unknownSymbolReturns404() throws Exception {
        mvc.perform(get("/prices/ZZZZ")).andExpect(status().isNotFound());
    }
}