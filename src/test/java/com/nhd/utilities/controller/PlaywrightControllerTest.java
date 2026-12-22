package com.nhd.utilities.controller;

import com.nhd.utilities.playwright.BspPlaywright;
import com.nhd.utilities.playwright.IndicesPlaywright;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlaywrightControllerTest {
    private final IndicesPlaywright indices = mock(IndicesPlaywright.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
        new PlaywrightController(mock(BspPlaywright.class), indices, 2, 5)).build();

    @Test
    void returnsCsvFilesWithDefaultDelays() throws Exception {
        LocalDate start = LocalDate.of(2025, 12, 22);
        when(indices.process("NIFTY 50", start, 2, 5)).thenReturn(List.of("first", "second"));
        mvc.perform(get("/playwright/indexRunner").param("indexName", " NIFTY 50 ").param("startDate", start.toString()))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$[0]").value("first"))
            .andExpect(jsonPath("$[1]").value("second"));
    }

    @Test
    void acceptsCustomDelaysOnPlaywrightRoute() throws Exception {
        mvc.perform(get("/playwright/indexRunner").param("indexName", "NIFTY 50")
                .param("startDate", "2026-01-01").param("stepSleep", "0").param("jobSleep", "3"))
            .andExpect(status().isOk());
        verify(indices).process("NIFTY 50", LocalDate.of(2026, 1, 1), 0, 3);
    }

    @Test
    void rejectsInvalidRequestsBeforeLaunchingBrowser() throws Exception {
        mvc.perform(get("/playwright/indexRunner").param("indexName", " ").param("startDate", "2026-01-01"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/playwright/indexRunner").param("indexName", "NIFTY 50").param("startDate", "2026-01-01")
                .param("stepSleep", "-1"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(indices);
    }
}
