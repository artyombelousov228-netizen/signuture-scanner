package ru.sigscan.model;

import java.time.Duration;

/**
 * Итоги поиска.
 *
 * @param filesScanned количество просмотренных файлов
 * @param matches      количество найденных совпадений
 * @param errors       количество файлов, которые не удалось прочитать
 * @param cancelled    {@code true}, если поиск остановлен пользователем
 * @param elapsed      затраченное время
 */
public record ScanSummary(long filesScanned, long matches, long errors,
                          boolean cancelled, Duration elapsed) {

    /**
     * Человекочитаемое описание итогов.
     *
     * @return строка для строки состояния и журнала
     */
    public String describe() {
        String prefix = cancelled ? "Поиск остановлен. " : "Поиск завершён. ";
        return String.format("%sПросмотрено файлов: %d, найдено совпадений: %d, ошибок доступа: %d, время: %d мс",
                prefix, filesScanned, matches, errors, elapsed.toMillis());
    }
}
