package com.nhd.utilities.crawler;

import com.nhd.utilities.web.Bot;
import com.nhd.utilities.web.BotUtil;
import com.nhd.utilities.web.CrawlerProperties;
import com.nhd.utilities.web.Page;
import com.nhd.utilities.web.PageLoadException;
import com.nhd.utilities.web.ParamNotFoundException;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class ConfiguredCrawler {
    private final CrawlerProperties crawlerProperties;

    public List<String> fetch(String configName, Map<String, String> parameters)
        throws IOException, InterruptedException {
        return fetch(configName, parameters, bot -> {});
    }

    List<String> fetch(String configName, Map<String, String> parameters, Consumer<Bot> configure)
        throws IOException, InterruptedException {
        Bot bot;
        try (InputStream config = new ClassPathResource("yamlConfigs/" + configName + ".yaml").getInputStream()) {
            bot = new Yaml(new Constructor(Bot.class, new LoaderOptions())).load(config);
        }
        try {
            configure.accept(bot);
            new BotUtil(bot, new HashMap<>(parameters), crawlerProperties).process();
        } catch (PageLoadException | ParamNotFoundException e) {
            throw new IOException("NSE crawler failed for " + configName, e);
        }
        return bot.getPages().stream()
            .filter(page -> Boolean.TRUE.equals(page.getPersistantData()))
            .map(Page::getResponseData)
            .toList();
    }
}
