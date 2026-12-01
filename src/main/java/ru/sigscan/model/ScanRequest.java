package ru.sigscan.model;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Параметры поиска: где искать, по каким сигнатурам и нужно ли заходить в подпапки.
 *
 * @param root       каталог (или одиночный файл) для поиска
 * @param signatures выбранные сигнатуры
 * @param recursive  {@code true} — обходить вложенные папки
 */
public record ScanRequest(Path root, List<Signature> signatures, boolean recursive) {

    /**
     * Проверяет обязательные поля и делает список сигнатур неизменяемым.
     */
    public ScanRequest {
        Objects.requireNonNull(root, "root");
        signatures = List.copyOf(signatures);
    }

    /**
     * Сколько первых байт каждого файла нужно прочитать,
     * чтобы проверить все выбранные сигнатуры.
     *
     * @return максимум из {@link Signature#requiredLength()}
     */
    public int maxHeaderSize() {
        return signatures.stream().mapToInt(Signature::requiredLength).max().orElse(0);
    }

    /**
     * Глубина обхода каталога.
     *
     * @return {@link Integer#MAX_VALUE} для рекурсивного поиска, иначе 1
     */
    public int maxDepth() {
        return recursive ? Integer.MAX_VALUE : 1;
    }
}
