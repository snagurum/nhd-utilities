package com.nhd.utilities.crawler;

import com.nhd.utilities.web.Bot;
import com.nhd.utilities.web.Page;

import com.nhd.utilities.playwright.DateSplitter;
import com.nhd.utilities.playwright.DateSplitter.DatePair;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BspCrawler {
    private static final DateTimeFormatter NSE_DATE = DateTimeFormatter.ofPattern("dd-MM-uuuu");

    private final ConfiguredCrawler crawler;
    private final ObjectMapper objectMapper;

    public ArrayNode fetch(String ticker, String series, LocalDate startDate)
        throws IOException, InterruptedException {
        LocalDate endDate = LocalDate.now();
        ArrayNode rows = objectMapper.createArrayNode();
        if (startDate.isAfter(endDate)) {
            return rows;
        }

        List<DatePair> ranges = DateSplitter.splitByYear(startDate, endDate);
        Map<String, String> parameters = Map.of("$gParam1$", ticker, "$gParam2$", series);
        for (String response : crawler.fetch("bsp", parameters, bot -> addHistoryPages(bot, ranges))) {
            JsonNode page = objectMapper.readTree(response);
            if (!(page instanceof ArrayNode records)) {
                throw new IOException("NSE legacy BSP response is not a JSON array for " + ticker);
            }
            rows.addAll(records);
        }
        return rows;
    }

    static void addHistoryPages(Bot bot, List<DatePair> ranges) {
        List<Page> pages = bot.getPages();
        Page template = pages.remove(pages.size() - 1);
        for (DatePair range : ranges) {
            Page page = new Page();
            BeanUtils.copyProperties(template, page);
            page.setUrl(template.getUrl()
                .replace("$startDate1$", NSE_DATE.format(range.startDate()))
                .replace("$endDate1$", NSE_DATE.format(range.endDate())));
            pages.add(page);
        }
    }
}
