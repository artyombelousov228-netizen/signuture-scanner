package ru.sigscan.service;

import ru.sigscan.exception.InvalidSignatureException;
import ru.sigscan.model.Signature;

import java.util.Arrays;
import java.util.List;

/**
 * Разбор и формирование текстового описания сигнатур
 * (HEX-шаблоны, смещения, строки файла базы).
 */
public final class SignatureParser {

    private static final int FIELD_COUNT = 5;
    private static final String FIELD_SEPARATOR = "|";
    private static final String WILDCARD = "??";

    /**
     * Служебный класс: создавать экземпляры не нужно.
     */
    private SignatureParser() {
    }

    /**
     * Разобранный HEX-шаблон.
     *
     * @param bytes значения байт
     * @param mask  {@code true} для байт, которые должны совпасть
     */
    public record BytePattern(byte[] bytes, boolean[] mask) {
    }

    /**
     * Разбирает HEX-строку. Допустимы пробелы, запятые, префикс «0x»
     * и «??» вместо любого байта: «4D 5A ?? 00», «4D5A??00», «0x4D 0x5A».
     *
     * @param text строка шаблона
     * @return байты и маска
     * @throws InvalidSignatureException если строка пуста или содержит недопустимые символы
     */
    public static BytePattern parseHex(String text) {
        String compact = compactHex(text);
        if (compact.length() % 2 != 0) {
            throw new InvalidSignatureException("Нечётное число HEX-символов (" + compact.length()
                    + "): каждый байт записывается двумя символами");
        }
        int length = compact.length() / 2;
        byte[] bytes = new byte[length];
        boolean[] mask = new boolean[length];
        for (int i = 0; i < length; i++) {
            String pair = compact.substring(2 * i, 2 * i + 2);
            mask[i] = !WILDCARD.equals(pair);
            bytes[i] = mask[i] ? parseByte(pair) : 0;
        }
        return new BytePattern(bytes, mask);
    }

    /**
     * Убирает из HEX-строки разделители и префиксы «0x».
     *
     * @param text исходная строка
     * @return непрерывная строка HEX-символов
     */
    private static String compactHex(String text) {
        if (text == null) {
            throw new InvalidSignatureException("Шаблон сигнатуры не задан");
        }
        String compact = text.replaceAll("(?i)0x", "").replaceAll("[\\s,]+", "");
        if (compact.isEmpty()) {
            throw new InvalidSignatureException("Шаблон сигнатуры пуст");
        }
        return compact;
    }

    /**
     * Преобразует пару HEX-символов в байт.
     *
     * @param pair два символа, например «4D»
     * @return значение байта
     */
    private static byte parseByte(String pair) {
        int high = Character.digit(pair.charAt(0), 16);
        int low = Character.digit(pair.charAt(1), 16);
        if (high < 0 || low < 0) {
            throw new InvalidSignatureException("Недопустимые символы в HEX-шаблоне: «" + pair + "»");
        }
        return (byte) (high * 16 + low);
    }

    /**
     * Разбирает смещение: десятичное число или HEX с префиксом «0x».
     *
     * @param text строка смещения, пустая строка означает 0
     * @return смещение в байтах
     * @throws InvalidSignatureException если строка не является числом
     */
    public static int parseOffset(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            return 0;
        }
        try {
            return value.toLowerCase().startsWith("0x")
                    ? Integer.parseInt(value.substring(2), 16)
                    : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new InvalidSignatureException(
                    "Смещение должно быть целым числом (например, 0 или 0x3C): «" + value + "»");
        }
    }

    /**
     * Разбирает список расширений, разделённых запятыми, точками с запятой или пробелами.
     *
     * @param text строка вида «exe, dll»
     * @return список расширений (возможно пустой)
     */
    public static List<String> parseExtensions(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split("[,;\\s]+"))
                .map(Signature::normalizeExtension)
                .filter(ext -> !ext.isEmpty())
                .toList();
    }

    /**
     * Создаёт сигнатуру из текстовых полей (форма в интерфейсе или строка базы).
     *
     * @param name        имя
     * @param offsetText  смещение
     * @param hexText     HEX-шаблон
     * @param extensions  расширения
     * @param description описание
     * @return готовая сигнатура
     * @throws InvalidSignatureException если любое из полей некорректно
     */
    public static Signature create(String name, String offsetText, String hexText,
                                   String extensions, String description) {
        BytePattern pattern = parseHex(hexText);
        return new Signature(name, description, parseOffset(offsetText),
                pattern.bytes(), pattern.mask(), parseExtensions(extensions));
    }

    /**
     * Разбирает строку файла базы: {@code имя|смещение|шаблон|расширения|описание}.
     *
     * @param line строка файла
     * @return сигнатура
     * @throws InvalidSignatureException если формат строки нарушен
     */
    public static Signature parseLine(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length != FIELD_COUNT) {
            throw new InvalidSignatureException(
                    "Ожидалось " + FIELD_COUNT + " полей через «|», найдено " + parts.length);
        }
        return create(parts[0], parts[1], parts[2], parts[3], parts[4]);
    }

    /**
     * Формирует строку файла базы для сигнатуры.
     *
     * @param signature сигнатура
     * @return строка формата {@code имя|смещение|шаблон|расширения|описание}
     */
    public static String formatLine(Signature signature) {
        return String.join(FIELD_SEPARATOR,
                signature.getName(),
                String.valueOf(signature.getOffset()),
                signature.getHexPattern(),
                String.join(",", signature.getExtensions()),
                signature.getDescription());
    }
}
