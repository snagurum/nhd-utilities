package com.nhd.utilities.playwright;

import com.nhd.utilities.playwright.DateSplitter.DatePair;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Response;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class IndicesPlaywright {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    @Value("${utilities.playwright.indices.csv-archive-dir:${utilities.playwright.bsp.csv-archive-dir:}}")
    private String csvArchiveDir = "";

    public List<String> process(String indexName, LocalDate startDate, int stepSleep, int jobSleep)
        throws IOException, InterruptedException {
        LocalDate endDate = LocalDate.now().minusDays(1);
        if (startDate.isAfter(endDate)) {
            return List.of();
        }

        Path directory = Files.createDirectories(Path.of(csvArchiveDir.isBlank() ? "csv-archive" : csvArchiveDir));
        List<String> downloads = new ArrayList<>();
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.firefox().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
            Page page = browser.newPage();
            step1(page);
            TimeUnit.SECONDS.sleep(stepSleep);
            step2(page);
            TimeUnit.SECONDS.sleep(stepSleep);
            step3(page, indexName);
            TimeUnit.SECONDS.sleep(stepSleep);
            step4(page);
            TimeUnit.SECONDS.sleep(stepSleep);
            for (DatePair range : DateSplitter.splitByYear(startDate, endDate)) {
                step5(page, range);
                TimeUnit.SECONDS.sleep(stepSleep);
                Download download = step6(page);
                Path archivedFile = archiveCsv(download.path(), directory, indexName, range);
                log.info("Archived index CSV for {} at {}", indexName, archivedFile.toAbsolutePath());
                downloads.add(Files.readString(archivedFile));
                download.delete();
                TimeUnit.SECONDS.sleep(stepSleep);
            }
        }
        TimeUnit.SECONDS.sleep(jobSleep);
        return downloads;
    }

    private static void step1(Page page) {
        page.navigate("https://nseindia.in/");
    }

    private static void step2(Page page) {
        page.navigate("https://www.nseindia.in/reports-indices-historical-index-data#");
    }

    private static void step3(Page page, String indexName) {
        page.locator("#hpReportIndexTypeSearchInput").selectOption(indexName.trim());
    }

    private static void step4(Page page) {
        page.locator("#hrFilterContainer a[data-val='Custom']").click();
    }

    static void step5(Page page, DatePair range) throws IOException {
        page.locator("#historicalDateFilter #startDate").evaluate(
            "(input, date) => input.value = date", range.startDate().format(DATE_FORMAT));
        page.locator("#historicalDateFilter #endDate").evaluate(
            "(input, date) => input.value = date", range.endDate().format(DATE_FORMAT));
        Response response = page.waitForResponse("**/api/historicalOR/indicesHistory?**",
            () -> page.locator("#historicalDateFilter .hpreport-getdata-btn").click());
        if (!response.ok()) {
            throw new IOException("NSE index report returned HTTP " + response.status() + " for " + range);
        }
    }

    private static Download step6(Page page) {
        return page.waitForDownload(() -> page.locator("#CFanncEquity-download").click());
    }

    static Path archiveCsv(Path source, Path directory, String indexName, DatePair range) throws IOException {
        String safeName = indexName.replaceAll("[^A-Za-z0-9_-]", "_");
        String prefix = "indices-" + safeName + "-" + range.startDate() + "-" + range.endDate() + "-";
        return Files.copy(source, directory.resolve(prefix + UUID.randomUUID() + ".csv"));
    }
}
