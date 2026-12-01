package ru.sigscan.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sigscan.exception.InvalidScanRequestException;
import ru.sigscan.model.ScanRequest;
import ru.sigscan.model.ScanResult;
import ru.sigscan.model.ScanSummary;
import ru.sigscan.model.Signature;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.EnumSet;
import java.util.function.BooleanSupplier;

/**
 * Поиск файлов по сигнатурам: обходит каталог, читает у каждого файла
 * начало (один раз) и проверяет его по всем выбранным сигнатурам.
 */
public class FileScanner {

    private static final Logger LOG = LogManager.getLogger(FileScanner.class);

    /**
     * Выполняет поиск.
     *
     * @param request   параметры поиска
     * @param listener  слушатель событий (прогресс, совпадения, ошибки)
     * @param cancelled проверка отмены: когда возвращает {@code true}, поиск прекращается
     * @return итоги поиска
     * @throws InvalidScanRequestException если путь не существует, недоступен или нет сигнатур
     * @throws IOException                 при сбое обхода файловой системы
     */
    public ScanSummary scan(ScanRequest request, ScanListener listener, BooleanSupplier cancelled)
            throws IOException {
        validate(request);
        LOG.info("Начат поиск: путь={}, сигнатур={}, вложенные папки={}",
                request.root(), request.signatures().size(), request.recursive());
        long startedAt = System.nanoTime();
        ScanVisitor visitor = new ScanVisitor(request, listener, cancelled);
        Files.walkFileTree(request.root(), EnumSet.noneOf(FileVisitOption.class), request.maxDepth(), visitor);
        ScanSummary summary = visitor.buildSummary(Duration.ofNanos(System.nanoTime() - startedAt));
        LOG.info(summary.describe());
        return summary;
    }

    /**
     * Проверяет параметры поиска до начала обхода.
     *
     * @param request параметры поиска
     */
    private void validate(ScanRequest request) {
        Path root = request.root();
        if (request.signatures().isEmpty()) {
            throw new InvalidScanRequestException("Не выбрано ни одной сигнатуры");
        }
        if (Files.notExists(root)) {
            throw new InvalidScanRequestException("Путь не существует: " + root);
        }
        if (!Files.isReadable(root)) {
            throw new InvalidScanRequestException("Нет прав на чтение: " + root);
        }
    }

    /**
     * Обходчик дерева каталогов, проверяющий каждый обычный файл.
     */
    private static final class ScanVisitor extends SimpleFileVisitor<Path> {

        private final ScanRequest request;
        private final ScanListener listener;
        private final BooleanSupplier cancelled;
        private final int headerSize;
        private long scanned;
        private long matches;
        private long errors;
        private boolean wasCancelled;

        /**
         * Создаёт обходчик.
         *
         * @param request   параметры поиска
         * @param listener  слушатель событий
         * @param cancelled признак отмены
         */
        ScanVisitor(ScanRequest request, ScanListener listener, BooleanSupplier cancelled) {
            this.request = request;
            this.listener = listener;
            this.cancelled = cancelled;
            this.headerSize = request.maxHeaderSize();
        }

        /**
         * Проверяет отмену перед входом в каталог.
         *
         * @param dir   каталог
         * @param attrs его атрибуты
         * @return продолжить или завершить обход
         */
        @Override
        public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
            return stopRequested() ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
        }

        /**
         * Проверяет обычный файл по сигнатурам.
         *
         * @param file файл
         * @param attrs его атрибуты
         * @return продолжить или завершить обход
         */
        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
            if (stopRequested()) {
                return FileVisitResult.TERMINATE;
            }
            if (attrs.isRegularFile()) {
                inspect(file, attrs.size());
            }
            return FileVisitResult.CONTINUE;
        }

        /**
         * Регистрирует недоступный файл или каталог и продолжает обход.
         *
         * @param file проблемный путь
         * @param exc  причина
         * @return всегда продолжить
         */
        @Override
        public FileVisitResult visitFileFailed(Path file, IOException exc) {
            registerError(file, exc);
            return FileVisitResult.CONTINUE;
        }

        /**
         * Единственное место проверки отмены: запоминает, что поиск остановлен пользователем.
         *
         * @return {@code true}, если обход нужно прекратить
         */
        private boolean stopRequested() {
            if (cancelled.getAsBoolean()) {
                wasCancelled = true;
            }
            return wasCancelled;
        }

        /**
         * Читает начало файла и сообщает о всех сработавших сигнатурах.
         *
         * @param file файл
         * @param size размер файла
         */
        private void inspect(Path file, long size) {
            try {
                byte[] header = readHeader(file);
                request.signatures().stream()
                        .filter(signature -> signature.matches(header))
                        .forEach(signature -> reportMatch(file, size, signature));
            } catch (IOException e) {
                registerError(file, e);
            }
            scanned++;
            listener.onFileScanned(file, scanned);
        }

        /**
         * Читает первые байты файла (достаточно для всех сигнатур).
         *
         * @param file файл
         * @return прочитанные байты (может быть меньше запрошенного для коротких файлов)
         * @throws IOException при ошибке чтения
         */
        private byte[] readHeader(Path file) throws IOException {
            try (InputStream in = Files.newInputStream(file)) {
                return in.readNBytes(headerSize);
            }
        }

        /**
         * Фиксирует совпадение и уведомляет слушателя.
         *
         * @param file      найденный файл
         * @param size      размер файла
         * @param signature сработавшая сигнатура
         */
        private void reportMatch(Path file, long size, Signature signature) {
            matches++;
            LOG.debug("Совпадение: {} -> {}", file, signature.getName());
            listener.onMatch(new ScanResult(file, size, signature));
        }

        /**
         * Фиксирует ошибку доступа и уведомляет слушателя.
         *
         * @param file проблемный путь
         * @param e    причина
         */
        private void registerError(Path file, IOException e) {
            errors++;
            LOG.warn("Не удалось прочитать {}: {}", file, e.toString());
            listener.onError(file, e);
        }

        /**
         * Формирует итоги поиска.
         *
         * @param elapsed затраченное время
         * @return итоги
         */
        ScanSummary buildSummary(Duration elapsed) {
            return new ScanSummary(scanned, matches, errors, wasCancelled, elapsed);
        }
    }
}
