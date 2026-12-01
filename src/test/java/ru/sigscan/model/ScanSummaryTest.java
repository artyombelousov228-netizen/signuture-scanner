package ru.sigscan.model;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanSummaryTest {

    @Test
    void completedScanIsDescribedWithAllCounters() {
        String text = new ScanSummary(9, 3, 1, false, Duration.ofMillis(42)).describe();
        assertTrue(text.startsWith("Поиск завершён"));
        assertTrue(text.contains("Просмотрено файлов: 9"));
        assertTrue(text.contains("найдено совпадений: 3"));
        assertTrue(text.contains("ошибок доступа: 1"));
        assertTrue(text.contains("42 мс"));
    }

    @Test
    void cancelledScanIsMarked() {
        String text = new ScanSummary(0, 0, 0, true, Duration.ZERO).describe();
        assertTrue(text.startsWith("Поиск остановлен"));
    }
}
