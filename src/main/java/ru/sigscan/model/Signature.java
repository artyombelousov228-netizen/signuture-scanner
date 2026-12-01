package ru.sigscan.model;

import ru.sigscan.exception.InvalidSignatureException;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Сигнатура файла: последовательность байт (с возможными «любыми» байтами),
 * которая должна находиться в файле начиная с заданного смещения.
 */
public final class Signature {

    /** Максимально допустимое смещение шаблона от начала файла. */
    public static final int MAX_OFFSET = 65_535;
    /** Максимально допустимая длина шаблона в байтах. */
    public static final int MAX_PATTERN_LENGTH = 256;
    private static final int MAX_NAME_LENGTH = 64;

    private final String name;
    private final String description;
    private final int offset;
    private final byte[] pattern;
    private final boolean[] mask;
    private final List<String> extensions;

    /**
     * Создаёт и проверяет сигнатуру.
     *
     * @param name        уникальное имя (без символа «|» и переводов строк)
     * @param description описание (может быть пустым)
     * @param offset      смещение шаблона от начала файла, 0..{@value #MAX_OFFSET}
     * @param pattern     байты шаблона
     * @param mask        для каждого байта: {@code true} — байт должен совпасть,
     *                    {@code false} — подходит любой байт
     * @param extensions  типичные расширения файлов этого типа
     * @throws InvalidSignatureException если какое-либо поле некорректно
     */
    public Signature(String name, String description, int offset,
                     byte[] pattern, boolean[] mask, List<String> extensions) {
        this.name = validateName(name);
        this.offset = validateOffset(offset);
        validatePattern(pattern, mask);
        this.pattern = pattern.clone();
        this.mask = mask.clone();
        this.description = sanitizeDescription(description);
        this.extensions = normalizeExtensions(extensions);
    }

    /**
     * Проверяет имя сигнатуры.
     *
     * @param name исходное имя
     * @return имя без пробелов по краям
     */
    private static String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidSignatureException("Имя сигнатуры не может быть пустым");
        }
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidSignatureException("Имя сигнатуры длиннее " + MAX_NAME_LENGTH + " символов");
        }
        if (trimmed.contains("|") || trimmed.contains("\n") || trimmed.contains("\r")) {
            throw new InvalidSignatureException("Имя не должно содержать символ «|» и переводы строк");
        }
        return trimmed;
    }

    /**
     * Проверяет смещение шаблона.
     *
     * @param offset смещение
     * @return то же смещение, если оно допустимо
     */
    private static int validateOffset(int offset) {
        if (offset < 0 || offset > MAX_OFFSET) {
            throw new InvalidSignatureException("Смещение должно быть в диапазоне 0.." + MAX_OFFSET);
        }
        return offset;
    }

    /**
     * Проверяет шаблон и маску.
     *
     * @param pattern байты шаблона
     * @param mask    маска значимых байт
     */
    private static void validatePattern(byte[] pattern, boolean[] mask) {
        if (pattern == null || mask == null || pattern.length == 0 || pattern.length != mask.length) {
            throw new InvalidSignatureException("Шаблон сигнатуры пуст или повреждён");
        }
        if (pattern.length > MAX_PATTERN_LENGTH) {
            throw new InvalidSignatureException("Шаблон длиннее " + MAX_PATTERN_LENGTH + " байт");
        }
        boolean hasFixedByte = IntStream.range(0, mask.length).anyMatch(i -> mask[i]);
        if (!hasFixedByte) {
            throw new InvalidSignatureException("Шаблон из одних «??» подходит любому файлу");
        }
    }

    /**
     * Убирает из описания символы, ломающие формат файла базы.
     *
     * @param description исходное описание
     * @return безопасное описание
     */
    private static String sanitizeDescription(String description) {
        if (description == null) {
            return "";
        }
        return description.replace('|', '/').replaceAll("[\\r\\n]+", " ").trim();
    }

    /**
     * Приводит расширения к нижнему регистру без ведущей точки.
     *
     * @param raw исходный список расширений
     * @return список уникальных непустых расширений
     */
    private static List<String> normalizeExtensions(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        return raw.stream()
                .map(Signature::normalizeExtension)
                .filter(ext -> !ext.isEmpty())
                .distinct()
                .toList();
    }

    /**
     * Нормализует одно расширение файла.
     *
     * @param extension расширение, например «.EXE»
     * @return «exe»
     */
    public static String normalizeExtension(String extension) {
        if (extension == null) {
            return "";
        }
        String value = extension.trim().toLowerCase(Locale.ROOT);
        return value.startsWith(".") ? value.substring(1) : value;
    }

    /**
     * Проверяет, соответствует ли начало файла сигнатуре.
     *
     * @param header первые байты файла (не менее {@link #requiredLength()})
     * @return {@code true}, если все значимые байты шаблона совпали
     */
    public boolean matches(byte[] header) {
        if (header.length < requiredLength()) {
            return false;
        }
        return IntStream.range(0, pattern.length)
                .allMatch(i -> !mask[i] || header[offset + i] == pattern[i]);
    }

    /**
     * Сколько байт от начала файла нужно прочитать для проверки.
     *
     * @return смещение + длина шаблона
     */
    public int requiredLength() {
        return offset + pattern.length;
    }

    /**
     * Шаблон в виде строки HEX, например «4D 5A ?? 00».
     *
     * @return строка байт через пробел, «??» — любой байт
     */
    public String getHexPattern() {
        return IntStream.range(0, pattern.length)
                .mapToObj(i -> mask[i] ? String.format("%02X", pattern[i]) : "??")
                .collect(Collectors.joining(" "));
    }

    /**
     * Длина шаблона в байтах.
     *
     * @return количество байт
     */
    public int getPatternLength() {
        return pattern.length;
    }

    /**
     * Имя сигнатуры.
     *
     * @return уникальное имя
     */
    public String getName() {
        return name;
    }

    /**
     * Описание сигнатуры.
     *
     * @return описание или пустая строка
     */
    public String getDescription() {
        return description;
    }

    /**
     * Смещение шаблона от начала файла.
     *
     * @return смещение в байтах
     */
    public int getOffset() {
        return offset;
    }

    /**
     * Типичные расширения файлов этого типа.
     *
     * @return неизменяемый список (может быть пустым)
     */
    public List<String> getExtensions() {
        return extensions;
    }

    /**
     * Сравнивает сигнатуры по имени без учёта регистра.
     *
     * @param other другой объект
     * @return {@code true}, если имена совпадают
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof Signature s && key().equals(s.key());
    }

    /**
     * Хеш по имени без учёта регистра.
     *
     * @return хеш-код
     */
    @Override
    public int hashCode() {
        return key().hashCode();
    }

    /**
     * Ключ сравнения сигнатур.
     *
     * @return имя в нижнем регистре
     */
    public String key() {
        return name.toLowerCase(Locale.ROOT);
    }

    /**
     * Текстовое представление.
     *
     * @return имя сигнатуры
     */
    @Override
    public String toString() {
        return name;
    }
}
