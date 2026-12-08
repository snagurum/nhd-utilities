package com.nhd.utilities.controller;

import com.nhd.utilities.crawler.BspCrawler;
import com.nhd.utilities.crawler.ConfiguredCrawler;
import com.nhd.utilities.crawler.DspCrawler;
import com.nhd.utilities.crawler.HolidayRow;
import com.nhd.utilities.crawler.TickerCrawler;
import com.nhd.utilities.crawler.TickerRow;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class MarketCrawlerController {
    private final ConfiguredCrawler crawler;
    private final ObjectMapper objectMapper;
    private final BspCrawler bspCrawler;
    private final DspCrawler dspCrawler;
    private final TickerCrawler tickerCrawler;

    @GetMapping("/crawler/holidays")
    public ResponseEntity<List<HolidayRow>> holidays() throws InterruptedException {
        try {
            List<HolidayRow> holidays = new ArrayList<>();
            for (String response : crawler.fetch("holidays", Map.of())) {
                JsonNode capitalMarket = objectMapper.readTree(response).path("CM");
                if (!capitalMarket.isArray()) {
                    throw new IOException("NSE holiday response has no CM array");
                }
                holidays.addAll(objectMapper.readerFor(new TypeReference<List<HolidayRow>>() {})
                    .readValue(capitalMarket));
            }
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(holidays);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "NSE holiday download failed", e);
        }
    }

    @GetMapping(value = "/crawler/dsp", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> dsp(@RequestParam String ticker) throws InterruptedException {
        if (ticker.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticker is required");
        }
        try {
            String details = dspCrawler.fetch(ticker);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(details);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "NSE DSP download failed", e);
        }
    }

    @GetMapping("/crawler/bsp")
    public ResponseEntity<ArrayNode> bsp(
        @RequestParam String ticker,
        @RequestParam String series,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate
    ) throws InterruptedException {
        if (ticker.isBlank() || series.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticker and series are required");
        }
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(bspCrawler.fetch(ticker, series, startDate));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "NSE legacy BSP download failed", e);
        }
    }

    @GetMapping("/crawler/tickers")
    public ResponseEntity<List<TickerRow>> tickers() throws InterruptedException {
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tickerCrawler.fetchTickers());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "NSE ticker download failed", e);
        }
    }
}
