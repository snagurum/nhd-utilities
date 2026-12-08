package com.nhd.utilities.crawler;

import com.nhd.utilities.controller.MarketCrawlerController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TickerCrawlerTest {
    @Test
    void returnsParsedNseColumnsInTheLoaderWireFormat() throws Exception {
        String csv = "\uFEFF" + """
            SYMBOL,NAME OF COMPANY,SERIES,DATE OF LISTING,PAID UP VALUE,MARKET LOT,ISIN NUMBER,FACE VALUE
            INFY,"Infosys, Limited",EQ,08-FEB-1995,5,1,INE009A01021,5
            """;
        List<TickerRow> tickers = TickerCrawler.parseCsv(csv);
        TickerCrawler crawler = mock(TickerCrawler.class);
        when(crawler.fetchTickers()).thenReturn(tickers);

        MockMvcBuilders.standaloneSetup(new MarketCrawlerController(mock(ConfiguredCrawler.class), new ObjectMapper(), mock(BspCrawler.class), mock(DspCrawler.class), crawler)).build()
            .perform(get("/crawler/tickers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].SYMBOL").value("INFY"))
            .andExpect(jsonPath("$[0]['NAME OF COMPANY']").value("Infosys, Limited"))
            .andExpect(jsonPath("$[0]['ISIN NUMBER']").value("INE009A01021"));
    }

    @Test
    void reportsUpstreamErrorsAsBadGateway() throws Exception {
        TickerCrawler crawler = mock(TickerCrawler.class);
        when(crawler.fetchTickers()).thenThrow(new IOException("NSE request failed"));

        MockMvcBuilders.standaloneSetup(new MarketCrawlerController(mock(ConfiguredCrawler.class), new ObjectMapper(), mock(BspCrawler.class), mock(DspCrawler.class), crawler)).build()
            .perform(get("/crawler/tickers"))
            .andExpect(status().isBadGateway());
    }
}
