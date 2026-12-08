package com.nhd.utilities.crawler;

import com.nhd.utilities.controller.MarketCrawlerController;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MarketCrawlerControllerTest {
    private final ConfiguredCrawler crawler = mock(ConfiguredCrawler.class);
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void returnsOnlyCapitalMarketHolidaysUsingTheExistingDateFormat() throws Exception {
        when(crawler.fetch("holidays", Map.of())).thenReturn(List.of("""
            {"CM":[{"tradingDate":"25-Dec-2026","weekDay":"Friday","description":"Christmas"}],
             "FO":[{"tradingDate":"26-Jan-2026"}]}
            """));

        MockMvcBuilders.standaloneSetup(new MarketCrawlerController(crawler, mapper, mock(BspCrawler.class), new DspCrawler(crawler, mapper), mock(TickerCrawler.class))).build()
            .perform(get("/crawler/holidays"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].tradingDate").value("25-Dec-2026"))
            .andExpect(jsonPath("$[0].description").value("Christmas"));
    }

    @Test
    void returnsTheOriginalQuoteJsonForTheRequestedTicker() throws Exception {
        String quote = "{\"priceInfo\":{\"lastPrice\":100.25}}";
        when(crawler.fetch("dsp", Map.of("$gParam1$", "M&M"))).thenReturn(List.of(quote));

        MockMvcBuilders.standaloneSetup(new MarketCrawlerController(crawler, mapper, mock(BspCrawler.class), new DspCrawler(crawler, mapper), mock(TickerCrawler.class))).build()
            .perform(get("/crawler/dsp").param("ticker", "M&M"))
            .andExpect(status().isOk())
            .andExpect(content().string(quote));
    }
}
