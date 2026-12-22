package com.nhd.utilities.playwright;

import com.nhd.utilities.controller.PlaywrightController;
import com.nhd.utilities.playwright.DateSplitter.DatePair;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.options.AriaRole;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BspPlaywrightTest {
    @Test
    void returnsRawCsvPerRangeAndBindsTheTickerAndStartDate() throws Exception {
        BspPlaywright browser = mock(BspPlaywright.class);
        String csv = "\uFEFFDATE,SERIES\r\n03-Dec-2026,EQ\r\n";
        LocalDate startDate = LocalDate.of(2026, 12, 3);
        when(browser.process("M&M", startDate, 2, 5)).thenReturn(List.of(csv));

        mockMvc(browser)
            .perform(get("/playwright/bspRunner").param("ticker", "m&m").param("startDate", startDate.toString()))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$[0]").value(csv));
    }

    @Test
    void rejectsInvalidStartDateBeforeLaunchingTheBrowser() throws Exception {
        BspPlaywright browser = mock(BspPlaywright.class);
        mockMvc(browser)
            .perform(get("/playwright/bspRunner").param("ticker", "INFY").param("startDate", "invalid"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(browser);
    }

    @Test
    void skipsBrowserWhenThereAreNoPendingDatesThroughYesterday() throws IOException, InterruptedException {
        assertThat(new BspPlaywright().process("INFY", LocalDate.now().plusDays(1), 0, 0)).isEmpty();
    }

    @Test
    void archivesOriginalBytesAndKeepsSeparateCopiesOnRetry(@TempDir Path directory) throws IOException {
        Path csv = Files.writeString(directory.resolve("download.csv"), "\uFEFFDATE,SERIES\r\n03-Dec-2026,EQ\r\n");
        DatePair range = new DatePair(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3));

        Path first = BspPlaywright.archiveCsv(csv, directory, "M&M", range);
        Path retry = BspPlaywright.archiveCsv(csv, directory, "M&M", range);

        assertThat(first).isNotEqualTo(retry);
        assertThat(Files.mismatch(csv, first)).isEqualTo(-1);
        assertThat(Files.mismatch(csv, retry)).isEqualTo(-1);
    }

    @Test
    void clicksExactSymbolInTheEquityDropdown() {
        SearchFixture fixture = new SearchFixture();
        when(fixture.exact.isVisible()).thenReturn(true);

        assertThat(BspPlaywright.step3(fixture.page, "SCI")).isTrue();

        verify(fixture.exact).click();
    }

    @Test
    void returnsNoMatchWhenNseExplicitlyShowsNoRecords() {
        SearchFixture fixture = new SearchFixture();
        when(fixture.noRecord.isVisible()).thenReturn(true);

        assertThat(BspPlaywright.step3(fixture.page, "SHUKRAPHAR")).isFalse();

        verify(fixture.exact, never()).click();
    }

    @Test
    void doesNotTreatAnUnresponsiveDropdownAsAnEmptySearch() {
        SearchFixture fixture = new SearchFixture();

        assertThatThrownBy(() -> BspPlaywright.step3(fixture.page, "SCI"))
            .isInstanceOf(TimeoutError.class);
    }

    private static class SearchFixture {
        private final Page page = mock(Page.class);
        private final Locator exact = mock(Locator.class);
        private final Locator noRecord = mock(Locator.class);

        SearchFixture() {
            Locator menu = mock(Locator.class);
            Locator options = mock(Locator.class);
            Locator filtered = mock(Locator.class, RETURNS_SELF);
            Locator tickerText = mock(Locator.class, RETURNS_SELF);
            when(page.locator("#async-navbar-search")).thenReturn(menu);
            when(page.locator(".line1 .rt")).thenReturn(tickerText);
            when(page.getByText(any(String.class), any(Page.GetByTextOptions.class))).thenReturn(tickerText);
            when(page.locator(".line2.equity")).thenReturn(mock(Locator.class));
            when(menu.getByRole(AriaRole.OPTION)).thenReturn(options);
            when(menu.locator(".not_found")).thenReturn(noRecord);
            when(options.filter(any(Locator.FilterOptions.class))).thenReturn(filtered);
            when(options.first()).thenReturn(mock(Locator.class));
            when(filtered.first()).thenReturn(exact);
            doAnswer(call -> {
                if (!call.<BooleanSupplier>getArgument(0).getAsBoolean()) {
                    throw new TimeoutError("No search response");
                }
                return null;
            }).when(page).waitForCondition(any(BooleanSupplier.class), any(Page.WaitForConditionOptions.class));
        }
    }

    @Test
    void acceptsPerRequestDelayOverridesInSeconds() throws Exception {
        BspPlaywright browser = mock(BspPlaywright.class);
        LocalDate startDate = LocalDate.of(2026, 12, 3);
        when(browser.process("INFY", startDate, 0, 7)).thenReturn(List.of());

        mockMvc(browser).perform(get("/playwright/bspRunner").param("ticker", "INFY")
                .param("startDate", startDate.toString()).param("stepSleep", "0").param("jobSleep", "7"))
            .andExpect(status().isOk());

        verify(browser).process("INFY", startDate, 0, 7);
    }

    @Test
    void rejectsNegativeDelayOverrides() throws Exception {
        BspPlaywright browser = mock(BspPlaywright.class);
        mockMvc(browser).perform(get("/playwright/bspRunner").param("ticker", "INFY")
                .param("startDate", "2026-12-03").param("stepSleep", "-1"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(browser);
    }

    private static MockMvc mockMvc(BspPlaywright browser) {
        return MockMvcBuilders.standaloneSetup(new PlaywrightController(browser, mock(IndicesPlaywright.class), 2, 5)).build();
    }
}
