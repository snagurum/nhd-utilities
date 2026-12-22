package com.nhd.utilities.playwright;

import com.nhd.utilities.playwright.DateSplitter.DatePair;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class IndicesPlaywrightTest {
    @Test
    void skipsBrowserWhenThereAreNoCompletedDays() throws Exception {
        assertThat(new IndicesPlaywright().process("NIFTY 50", LocalDate.now(), 0, 0)).isEmpty();
    }

    @Test
    void archivesRawCsvWithoutOverwritingEarlierDownloads(@TempDir Path directory) throws IOException {
        DatePair range = new DatePair(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        String csv = "\uFEFFDate,Close\r\n01-Jan-2024,100\r\n";
        Path source = Files.writeString(directory.resolve("download"), csv);

        Path first = IndicesPlaywright.archiveCsv(source, directory, "NIFTY 50/TR", range);
        Path second = IndicesPlaywright.archiveCsv(source, directory, "NIFTY 50/TR", range);

        assertThat(first.getFileName().toString()).startsWith("indices-NIFTY_50_TR-2024-01-01-2024-12-31-")
            .endsWith(".csv");
        assertThat(second).isNotEqualTo(first);
        assertThat(Files.readString(first)).isEqualTo(csv);
        assertThat(Files.readString(second)).isEqualTo(csv);
    }
}
