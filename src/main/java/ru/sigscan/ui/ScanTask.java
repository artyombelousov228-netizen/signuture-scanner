package ru.sigscan.ui;

import javafx.application.Platform;
import javafx.concurrent.Task;
import ru.sigscan.model.ScanRequest;
import ru.sigscan.model.ScanResult;
import ru.sigscan.model.ScanSummary;
import ru.sigscan.service.FileScanner;
import ru.sigscan.service.ScanListener;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Фоновая задача поиска. Передаёт найденные файлы в поток интерфейса
 * и обновляет сообщение о ходе работы.
 */
public class ScanTask extends Task<ScanSummary> {

    private final FileScanner scanner;
    private final ScanRequest request;
    private final Consumer<ScanResult> onMatch;
    private final AtomicLong matchCount = new AtomicLong();

    /**
     * Создаёт задачу.
     *
     * @param scanner сервис поиска
     * @param request параметры поиска
     * @param onMatch получатель найденных файлов (вызывается в потоке JavaFX)
     */
    public ScanTask(FileScanner scanner, ScanRequest request, Consumer<ScanResult> onMatch) {
        this.scanner = scanner;
        this.request = request;
        this.onMatch = onMatch;
    }

    /**
     * Выполняет поиск в фоновом потоке.
     *
     * @return итоги поиска
     * @throws Exception если поиск завершился ошибкой
     */
    @Override
    protected ScanSummary call() throws Exception {
        return scanner.scan(request, new ProgressListener(), this::isCancelled);
    }

    /**
     * Передаёт результат в интерфейс, если поиск не был остановлен: иначе запоздавшие
     * результаты остановленного поиска попали бы в таблицу следующего поиска.
     *
     * @param result найденный файл
     */
    private void acceptIfActive(ScanResult result) {
        if (!isCancelled()) {
            onMatch.accept(result);
        }
    }

    /**
     * Слушатель, переводящий события поиска в обновления интерфейса.
     */
    private final class ProgressListener implements ScanListener {

        /**
         * Обновляет сообщение о ходе работы.
         *
         * @param file  текущий файл
         * @param count число просмотренных файлов
         */
        @Override
        public void onFileScanned(Path file, long count) {
            Path name = file.getFileName();
            updateMessage(String.format("Просмотрено файлов: %d, найдено: %d  |  %s",
                    count, matchCount.get(), name == null ? file : name));
        }

        /**
         * Передаёт найденный файл в поток интерфейса.
         *
         * @param result найденный файл
         */
        @Override
        public void onMatch(ScanResult result) {
            matchCount.incrementAndGet();
            Platform.runLater(() -> acceptIfActive(result));
        }
    }
}
