package ru.sigscan.model;

import java.nio.file.Path;

/**
 * Найденный файл и сигнатура, которой он соответствует.
 *
 * @param path      путь к файлу
 * @param size      размер файла в байтах
 * @param signature сработавшая сигнатура
 */
public record ScanResult(Path path, long size, Signature signature) {

    /**
     * Имя файла без каталога.
     *
     * @return имя файла
     */
    public String fileName() {
        Path name = path.getFileName();
        return name == null ? path.toString() : name.toString();
    }
}
