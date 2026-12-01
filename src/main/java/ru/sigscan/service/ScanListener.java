package ru.sigscan.service;

import ru.sigscan.model.ScanResult;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Слушатель событий поиска. Все методы необязательны для переопределения.
 */
public interface ScanListener {

    /**
     * Вызывается после просмотра каждого файла.
     *
     * @param file  просмотренный файл
     * @param count сколько файлов просмотрено всего
     */
    default void onFileScanned(Path file, long count) {
    }

    /**
     * Вызывается при обнаружении совпадения.
     *
     * @param result найденный файл и сигнатура
     */
    default void onMatch(ScanResult result) {
    }

    /**
     * Вызывается, если файл или каталог не удалось прочитать.
     *
     * @param file  проблемный путь
     * @param error причина
     */
    default void onError(Path file, IOException error) {
    }
}
