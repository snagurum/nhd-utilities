package com.nhd.utilities.crawler;

import com.nhd.utilities.web.Bot;
import com.nhd.utilities.web.Page;

import com.nhd.utilities.controller.MarketCrawlerController;
import com.nhd.utilities.playwright.DateSplitter.DatePair;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BspCrawlerTest {
    @Test
    void preservesTheExistingBspPayloadAcrossWindows() throws Exception {
        ConfiguredCrawler crawler = mock(ConfiguredCrawler.class);
        when(crawler.fetch(eq("bsp"), eq(Map.of("$gParam1$", "M&M", "$gParam2$", "EQ,BL")), any()))
            .thenReturn(List.of("[{\"chSymbol\":\"M&M\",\"chSeries\":\"EQ\"}]",
                "[{\"chSymbol\":\"M&M\",\"chSeries\":\"BL\"}]"));
        BspCrawler historical = new BspCrawler(crawler, new ObjectMapper());

        MockMvcBuilders.standaloneSetup(new MarketCrawlerController(crawler, new ObjectMapper(), historical, mock(DspCrawler.class), mock(TickerCrawler.class))).build()
            .perform(get("/crawler/bsp").param("ticker", "M&M")
                .param("series", "EQ,BL").param("startDate", "2020-12-31"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].chSymbol").value("M&M"))
            .andExpect(jsonPath("$[1].chSeries").value("BL"));
    }

    @Test
    void buildsOneHistoryPagePerRangeAfterTheSetupPages() {
        Bot bot = new Bot();
        Page landing = new Page();
        Page template = new Page();
        template.setUrl("https://example.test/?from=$startDate1$&to=$endDate1$");
        template.setPersistantData(true);
        bot.setPages(new ArrayList<>(List.of(landing, template)));

        BspCrawler.addHistoryPages(bot, List.of(
            new DatePair(LocalDate.of(2020, 12, 31), LocalDate.of(2020, 12, 31)),
            new DatePair(LocalDate.of(2021, 1, 1), LocalDate.of(2021, 1, 7))));

        assertThat(bot.getPages().get(0)).isSameAs(landing);
        assertThat(bot.getPages().subList(1, 3)).extracting(Page::getUrl).containsExactly(
            "https://example.test/?from=31-12-2020&to=31-12-2020",
            "https://example.test/?from=01-01-2021&to=07-01-2021");
        assertThat(bot.getPages().subList(1, 3)).allMatch(page -> Boolean.TRUE.equals(page.getPersistantData()));
    }
}
