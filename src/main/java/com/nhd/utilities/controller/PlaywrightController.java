package com.nhd.utilities.controller;

import com.nhd.utilities.playwright.BspPlaywright;
import com.nhd.utilities.playwright.IndicesPlaywright;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/playwright")
@Slf4j
public class PlaywrightController {
    private final BspPlaywright bspPlaywright;
    private final IndicesPlaywright indicesPlaywright;
    private final int defaultStepSleep;
    private final int defaultJobSleep;

    public PlaywrightController(
        BspPlaywright bspPlaywright,
        IndicesPlaywright indicesPlaywright,
        @Value("${utilities.playwright.bsp.step-sleep-seconds}") int defaultStepSleep,
        @Value("${utilities.playwright.bsp.job-sleep-seconds}") int defaultJobSleep
    ) {
        this.bspPlaywright = bspPlaywright;
        this.indicesPlaywright = indicesPlaywright;
        this.defaultStepSleep = defaultStepSleep;
        this.defaultJobSleep = defaultJobSleep;
    }

    @GetMapping("/bspRunner")
    public ResponseEntity<List<String>> runBsp(
        @RequestParam String ticker,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) Integer stepSleep,
        @RequestParam(required = false) Integer jobSleep
    ) throws IOException, InterruptedException {
        if (ticker.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticker is required");
        }
        int stepDelay = stepSleep == null ? defaultStepSleep : stepSleep;
        int jobDelay = jobSleep == null ? defaultJobSleep : jobSleep;
        validateDelays(stepDelay, jobDelay);
        String symbol = ticker.strip().toUpperCase(Locale.ROOT);
        log.info("Playwright BSP request received for {} from {}", symbol, startDate);
        List<String> csvFiles = bspPlaywright.process(symbol, startDate, stepDelay, jobDelay);
        log.info("Playwright BSP request completed for {} ({} CSVs)", symbol, csvFiles.size());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(csvFiles);
    }

    @GetMapping("/indexRunner")
    public ResponseEntity<List<String>> runIndex(
        @RequestParam String indexName,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) Integer stepSleep,
        @RequestParam(required = false) Integer jobSleep
    ) throws IOException, InterruptedException {
        if (indexName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Index name is required");
        }
        int stepDelay = stepSleep == null ? defaultStepSleep : stepSleep;
        int jobDelay = jobSleep == null ? defaultJobSleep : jobSleep;
        validateDelays(stepDelay, jobDelay);
        String name = indexName.strip();
        log.info("Playwright index request received for {} from {}", name, startDate);
        List<String> csvFiles = indicesPlaywright.process(name, startDate, stepDelay, jobDelay);
        log.info("Playwright index request completed for {} ({} CSVs)", name, csvFiles.size());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(csvFiles);
    }

    private static void validateDelays(int stepDelay, int jobDelay) {
        if (stepDelay < 0 || jobDelay < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sleep durations must be non-negative seconds");
        }
    }
}
