package ru.sigscan.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sigscan.model.ExtensionCheck;
import ru.sigscan.model.FileMetadata;
import ru.sigscan.model.Signature;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.DosFileAttributes;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Чтение метаданных файла: размер, даты, владелец, права, заголовок и SHA-256.
 */
public class MetadataReader {

    /** Файлы больше этого размера не хешируются, чтобы не блокировать работу. */
    public static final long MAX_HASH_SIZE = 512L * 1024 * 1024;
    private static final Logger LOG = LogManager.getLogger(MetadataReader.class);
    private static final int HEADER_PREVIEW_BYTES = 16;
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final String UNAVAILABLE = "недоступно";

    /**
     * Собирает метаданные файла.
     *
     * @param file      путь к файлу
     * @param signature сигнатура, по которой файл найден (может быть {@code null})
     * @return метаданные
     * @throws IOException если файл недоступен для чтения
     */
    public FileMetadata read(Path file, Signature signature) throws IOException {
        BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class);
        String extension = extensionOf(file);
        LOG.debug("Чтение метаданных файла {}", file);
        return new FileMetadata(
                file, extension, attrs.size(),
                attrs.creationTime().toInstant(), attrs.lastModifiedTime().toInstant(),
                attrs.lastAccessTime().toInstant(),
                readOwner(file), readAttributes(file), readHeaderHex(file),
                computeHash(file, attrs.size()),
                signature, checkExtension(extension, signature));
    }

    /**
     * Извлекает расширение из имени файла.
     *
     * @param file путь к файлу
     * @return расширение в нижнем регистре без точки или пустая строка
     */
    public static String extensionOf(Path file) {
        Path fileName = file.getFileName();
        String name = fileName == null ? "" : fileName.toString();
        int dot = name.lastIndexOf('.');
        return dot <= 0 || dot == name.length() - 1 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * Сравнивает расширение файла с типичными расширениями сигнатуры.
     *
     * @param extension расширение файла
     * @param signature сигнатура (может быть {@code null})
     * @return результат проверки
     */
    public static ExtensionCheck checkExtension(String extension, Signature signature) {
        if (signature == null || signature.getExtensions().isEmpty()) {
            return ExtensionCheck.UNKNOWN;
        }
        if (extension.isEmpty()) {
            return ExtensionCheck.NO_EXTENSION;
        }
        return signature.getExtensions().contains(extension) ? ExtensionCheck.MATCH : ExtensionCheck.MISMATCH;
    }

    /**
     * Определяет владельца файла.
     *
     * @param file путь к файлу
     * @return имя владельца или «недоступно»
     */
    private String readOwner(Path file) {
        try {
            return Files.getOwner(file).getName();
        } catch (IOException | UnsupportedOperationException e) {
            LOG.debug("Владелец файла {} недоступен: {}", file, e.getMessage());
            return UNAVAILABLE;
        }
    }

    /**
     * Определяет права доступа (POSIX) или атрибуты (DOS) файла.
     *
     * @param file путь к файлу
     * @return строка вида «rwxr-xr-x, группа users» или «readonly, hidden»
     */
    private String readAttributes(Path file) {
        try {
            PosixFileAttributes posix = Files.readAttributes(file, PosixFileAttributes.class);
            return PosixFilePermissions.toString(posix.permissions()) + ", группа " + posix.group().getName();
        } catch (UnsupportedOperationException | IOException posixFailure) {
            return readDosAttributes(file);
        }
    }

    /**
     * Определяет DOS-атрибуты файла (Windows).
     *
     * @param file путь к файлу
     * @return перечень включённых атрибутов или «недоступно»
     */
    private String readDosAttributes(Path file) {
        try {
            DosFileAttributes dos = Files.readAttributes(file, DosFileAttributes.class);
            List<String> flags = new ArrayList<>();
            addIf(dos.isReadOnly(), "только чтение", flags);
            addIf(dos.isHidden(), "скрытый", flags);
            addIf(dos.isSystem(), "системный", flags);
            addIf(dos.isArchive(), "архивный", flags);
            return flags.isEmpty() ? "обычный" : String.join(", ", flags);
        } catch (UnsupportedOperationException | IOException e) {
            return UNAVAILABLE;
        }
    }

    /**
     * Добавляет название атрибута в список, если атрибут включён.
     *
     * @param enabled включён ли атрибут
     * @param name    название атрибута
     * @param flags   список включённых атрибутов
     */
    private static void addIf(boolean enabled, String name, List<String> flags) {
        if (enabled) {
            flags.add(name);
        }
    }

    /**
     * Читает первые байты файла и записывает их в HEX.
     *
     * @param file путь к файлу
     * @return HEX-строка с пробелами
     * @throws IOException при ошибке чтения
     */
    private String readHeaderHex(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            byte[] head = in.readNBytes(HEADER_PREVIEW_BYTES);
            return head.length == 0 ? "(файл пуст)" : HexFormat.ofDelimiter(" ").withUpperCase().formatHex(head);
        }
    }

    /**
     * Вычисляет SHA-256 файла, если он не слишком велик.
     *
     * @param file путь к файлу
     * @param size размер файла
     * @return HEX-строка хеша или пояснение, почему хеш не рассчитан
     * @throws IOException при ошибке чтения или прерывании потока
     */
    private String computeHash(Path file, long size) throws IOException {
        if (size > MAX_HASH_SIZE) {
            return "не рассчитывался (файл больше " + MAX_HASH_SIZE / (1024 * 1024) + " МБ)";
        }
        MessageDigest digest = newDigest();
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream in = Files.newInputStream(file)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedIOException("Расчёт хеша прерван");
                }
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * Создаёт объект для расчёта SHA-256.
     *
     * @return {@link MessageDigest}
     */
    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен в этой JVM", e);
        }
    }
}
