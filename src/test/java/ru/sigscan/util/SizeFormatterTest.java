package ru.sigscan.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SizeFormatterTest {

    @Test
    void formatsBytes() {
        assertEquals("0 Б", SizeFormatter.humanReadable(0));
        assertEquals("1023 Б", SizeFormatter.humanReadable(1023));
    }

    @Test
    void formatsLargerUnits() {
        assertEquals("1.0 КБ", SizeFormatter.humanReadable(1024));
        assertEquals("1.5 КБ", SizeFormatter.humanReadable(1536));
        assertEquals("5.0 МБ", SizeFormatter.humanReadable(5L * 1024 * 1024));
    }

    @Test
    void negativeIsTreatedAsZero() {
        assertEquals("0 Б", SizeFormatter.humanReadable(-5));
    }
}
