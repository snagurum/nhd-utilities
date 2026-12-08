package com.nhd.utilities.crawler;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DspCrawler {
    private final ConfiguredCrawler crawler;
    private final ObjectMapper objectMapper;

    public String fetch(String ticker) throws IOException, InterruptedException {
        String details = crawler.fetch("dsp", Map.of("$gParam1$", ticker)).stream()
            .findFirst().orElseThrow(() -> new IOException("NSE returned no quote details"));
        if (details.isBlank() || !objectMapper.readTree(details).isObject()) {
            throw new IOException("NSE quote details are not a JSON object");
        }
        return details;
    }
}
