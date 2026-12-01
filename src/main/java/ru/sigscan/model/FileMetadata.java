package ru.sigscan.model;

import ru.sigscan.util.SizeFormatter;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Метаданные найденного файла.
 *
 * @param path           полный путь
 * @param extension      расширение в нижнем регистре (пустое, если его нет)
 * @param size           размер в байтах
 * @param created        время создания (на некоторых ФС совпадает с временем изменения)
 * @param modified       время последнего изменения
 * @param accessed       время последнего доступа
 * @param owner          владелец файла
 * @param attributes     права доступа или атрибуты файла
 * @param headerHex      первые байты файла в HEX
 * @param sha256         контрольная сумма SHA-256 (или причина её отсутствия)
 * @param signature      сигнатура, по которой файл найден
 * @param extensionCheck результат сравнения расширения с сигнатурой
 */
public record FileMetadata(Path path, String extension, long size,
                           Instant created, Instant modified, Instant accessed,
                           String owner, String attributes, String headerHex, String sha256,
                           Signature signature, ExtensionCheck extensionCheck) {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    /**
     * Представление метаданных для таблицы «свойство — значение».
     *
     * @return упорядоченное отображение подписей на значения
     */
    public Map<String, String> toDisplayMap() {
        Map<String, String> map = new LinkedHashMap<>();
        addFileInfo(map);
        addTimes(map);
        addSecurity(map);
        addSignatureInfo(map);
        return map;
    }

    /**
     * Добавляет имя, путь и размер.
     *
     * @param map целевая таблица
     */
    private void addFileInfo(Map<String, String> map) {
        Path fileName = path.getFileName();
        map.put("Имя файла", fileName == null ? path.toString() : fileName.toString());
        map.put("Полный путь", path.toString());
        map.put("Расширение", extension.isEmpty() ? "(нет)" : "." + extension);
        map.put("Размер", SizeFormatter.humanReadable(size) + " (" + size + " байт)");
    }

    /**
     * Добавляет даты создания, изменения и доступа.
     *
     * @param map целевая таблица
     */
    private void addTimes(Map<String, String> map) {
        map.put("Создан", DATE_FORMAT.format(created));
        map.put("Изменён", DATE_FORMAT.format(modified));
        map.put("Последний доступ", DATE_FORMAT.format(accessed));
    }

    /**
     * Добавляет владельца, права, заголовок и хеш.
     *
     * @param map целевая таблица
     */
    private void addSecurity(Map<String, String> map) {
        map.put("Владелец", owner);
        map.put("Права / атрибуты", attributes);
        map.put("Первые байты (HEX)", headerHex);
        map.put("SHA-256", sha256);
    }

    /**
     * Добавляет сведения о сигнатуре и проверке расширения.
     *
     * @param map целевая таблица
     */
    private void addSignatureInfo(Map<String, String> map) {
        if (signature == null) {
            return;
        }
        map.put("Сигнатура", signature.getName() + " [" + signature.getHexPattern() + "]");
        map.put("Описание", signature.getDescription().isEmpty() ? "—" : signature.getDescription());
        map.put("Проверка расширения", describeExtensionCheck());
    }

    /**
     * Текст результата сравнения расширения с сигнатурой.
     *
     * @return пояснение для пользователя
     */
    private String describeExtensionCheck() {
        return switch (extensionCheck) {
            case MATCH -> "расширение .%s типично для этого формата".formatted(extension);
            case MISMATCH -> "ВНИМАНИЕ: расширение .%s нетипично для «%s» (возможна маскировка)"
                    .formatted(extension, signature.getName());
            case NO_EXTENSION -> "у файла нет расширения";
            case UNKNOWN -> "для сигнатуры не заданы типичные расширения";
        };
    }
}
