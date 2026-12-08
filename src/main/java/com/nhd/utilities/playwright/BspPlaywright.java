package com.nhd.utilities.playwright;

import com.nhd.utilities.playwright.DateSplitter.DatePair;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitUntilState;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class BspPlaywright {
    @Value("${utilities.playwright.bsp.csv-archive-dir:}")
    private String csvArchiveDir = "";

    public List<String> process(String ticker, LocalDate startDate, int stepSleep, int jobSleep)
        throws IOException, InterruptedException {
        LocalDate endDate = LocalDate.now().minusDays(1);
        if (startDate.isAfter(endDate)) {
            return List.of();
        }

        List<DatePair> dateRanges = DateSplitter.splitByYear(startDate, endDate);
        List<String> downloads = new ArrayList<>();
        Path archiveDirectory = csvArchiveDir.isBlank()
            ? null : Files.createDirectories(Path.of(csvArchiveDir));

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.firefox().launch(
                 new BrowserType.LaunchOptions().setHeadless(true))) {
            Page page = browser.newPage();
            step1(page);
            TimeUnit.SECONDS.sleep(stepSleep);
            step2(page, ticker);
            TimeUnit.SECONDS.sleep(stepSleep);
            boolean found = step3(page, ticker);
            TimeUnit.SECONDS.sleep(stepSleep);
            if (!found) {
                log.info("NSE search returned no exact equity match for {}", ticker);
                return List.of();
            }
            step4(page);
            TimeUnit.SECONDS.sleep(stepSleep);
            step5(page);
            TimeUnit.SECONDS.sleep(stepSleep);
            for (DatePair range : dateRanges) {
                step6(page, range.startDate(), range.endDate());
                TimeUnit.SECONDS.sleep(stepSleep);
                Download download = step7(page);
                Path downloadedFile = download.path();
                if (archiveDirectory != null) {
                    Path archivedFile = archiveCsv(downloadedFile, archiveDirectory, ticker, range);
                    log.info("Archived BSP CSV for {} at {}", ticker, archivedFile.toAbsolutePath());
                }
                downloads.add(Files.readString(downloadedFile));
                download.delete();
                TimeUnit.SECONDS.sleep(stepSleep);
            }
        }
        TimeUnit.SECONDS.sleep(jobSleep);
        return downloads;
    }

    private static void step1(Page page) {
        page.navigate("https://"+"nse"+"india"+"."+"in/",
            new Page.NavigateOptions().setWaitUntil(WaitUntilState.LOAD));
    }

    private static void step2(Page page, String ticker) {
        page.locator("#mainGetQuoteSearchBar").fill(ticker);
    }

    static boolean step3(Page page, String ticker) {
        Locator menu = page.locator("#async-navbar-search");
        Locator options = menu.getByRole(AriaRole.OPTION);
        Locator tickerText = page.locator(".line1 .rt")
            .and(page.getByText(ticker, new Page.GetByTextOptions().setExact(true)));
        Locator exact = options.filter(new Locator.FilterOptions().setHas(tickerText))
            .filter(new Locator.FilterOptions().setHas(page.locator(".line2.equity"))).first();
        Locator noRecord = menu.locator(".not_found");
        try {
            page.waitForCondition(() -> exact.isVisible() || noRecord.isVisible(),
                new Page.WaitForConditionOptions().setTimeout(10_000));
        } catch (TimeoutError e) {
            if (options.first().isVisible()) {
                return false;
            }
            throw e;
        }

        if (!exact.isVisible()) {
            return false;
        }
        exact.click();
        page.waitForURL(url -> isEquityQuoteForTicker(url, ticker));
        return true;
    }

    private static boolean isEquityQuoteForTicker(String url, String ticker) {
        String path = URI.create(url).getPath();
        if (path == null) {
            return false;
        }
        String[] parts = path.split("/");
        return parts.length >= 4 && "get-quote".equals(parts[1]) && "equity".equals(parts[2])
            && ticker.equalsIgnoreCase(parts[3]);
    }

    private static void step4(Page page) {
        Locator historicalData = page.getByText("Historical Data", new Page.GetByTextOptions().setExact(true));
        historicalData.scrollIntoViewIfNeeded();
        historicalData.click();
    }

    private static void step5(Page page) {
        page.locator("button.series-dropdown-btn:visible").click();
        page.locator(".series-dropdown-box:visible label[for='Select All Series'] input[type='checkbox']")
            .check();
        if (page.locator(".series-dropdown-box").isVisible()) {
            page.locator("button.series-dropdown-btn:visible").click();
        }
    }

    private static void step6(Page page, LocalDate startDate, LocalDate endDate) {
        Locator fromDate = page.locator("input[type='date']#fromDate:visible");
        if (!fromDate.isVisible()) {
            page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Open Calender to Select Date").setExact(true)).click();
        }
        fromDate.fill(startDate.toString());
        Locator toDate = page.locator("input[type='date']#toDate:visible");
        toDate.fill(endDate.toString());
        page.getByRole(AriaRole.BUTTON,
            new Page.GetByRoleOptions().setName("GO").setExact(true)).click();
    }

    private static Download step7(Page page) {
        return page.waitForDownload(() -> page.locator(
            "button:has-text('Download'):visible, a:has-text('Download'):visible, "
                + "[title*='download' i]:visible, [aria-label*='download' i]:visible").first().click());
    }

    static Path archiveCsv(Path source, Path directory, String ticker, DatePair range) throws IOException {
        String safeTicker = ticker.replaceAll("[^A-Za-z0-9_-]", "_");
        String prefix = "bsp-" + safeTicker + "-" + range.startDate() + "-" + range.endDate() + "-";
        Path archivedFile = Files.createTempFile(directory, prefix, ".csv");
        try {
            return Files.copy(source, archivedFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Files.deleteIfExists(archivedFile);
            throw e;
        }
    }
}
