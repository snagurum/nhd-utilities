package com.nhd.utilities.web;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Component
@Data
@ConfigurationProperties(prefix = "utilities.crawler")
public class CrawlerProperties {

    private int connectTimeoutSeconds = 10;
    private int defaultRequestTimeoutSeconds = 10;
    private int requestDelayMillis = 1000;
    private int dspRequestDelayMillis = 1000;
    private int dspProgressLogInterval = 100;

}
