package ru.sigscan.util;

import java.util.Locale;

/**
 * Преобразование размера файла в читаемый вид.
 */
public final class SizeFormatter {

    private static final String[] UNITS = {"Б", "КБ", "МБ", "ГБ", "ТБ"};
    private static final int STEP = 1024;

    /**
     * Служебный класс: создавать экземпляры не нужно.
     */
    private SizeFormatter() {
    }

    /**
     * Форматирует размер, например 1536 → «1.5 КБ».
     *
     * @param bytes размер в байтах (отрицательные значения считаются нулём)
     * @return строка с единицей измерения
     */
    public static String humanReadable(long bytes) {
        double value = Math.max(bytes, 0);
        int unit = 0;
        while (value >= STEP && unit < UNITS.length - 1) {
            value /= STEP;
            unit++;
        }
        if (unit == 0) {
            return (long) value + " " + UNITS[0];
        }
        return String.format(Locale.ROOT, "%.1f %s", value, UNITS[unit]);
    }
}
