package com.nhd.utilities.crawler;

import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;


import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TickerCrawler {
    private static final CsvMapper CSV_MAPPER = new CsvMapper();
    private static final CsvSchema CSV_SCHEMA = CsvSchema.builder()
        .addColumn("SYMBOL")
        .addColumn("NAME OF COMPANY")
        .addColumn("SERIES")
        .addColumn("DATE OF LISTING")
        .addColumn("PAID UP VALUE")
        .addColumn("MARKET LOT")
        .addColumn("ISIN NUMBER")
        .addColumn("FACE VALUE")
        .build().withHeader();

    private final ConfiguredCrawler crawler;

    public List<TickerRow> fetchTickers() throws IOException, InterruptedException {
        List<TickerRow> tickers = new ArrayList<>();
        for (String response : crawler.fetch("ticker", Map.of())) {
            tickers.addAll(parseCsv(response));
        }
        if (tickers.isEmpty()) {
            throw new IOException("NSE returned no ticker rows");
        }
        return tickers;
    }

    static List<TickerRow> parseCsv(String csv) throws IOException {
        String content = csv.startsWith("\uFEFF") ? csv.substring(1) : csv;
        try (MappingIterator<TickerRow> rows =
                 CSV_MAPPER.readerFor(TickerRow.class).with(CSV_SCHEMA).readValues(content)) {
            List<TickerRow> tickers = rows.readAll();
            if (tickers.stream().anyMatch(row -> row.getSymbol() == null || row.getSymbol().isBlank())) {
                throw new IOException("NSE ticker CSV has a row without a symbol");
            }
            return tickers;
        }
    }
}
