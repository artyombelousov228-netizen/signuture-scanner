package ru.sigscan.ui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sigscan.exception.InvalidScanRequestException;
import ru.sigscan.model.ScanRequest;
import ru.sigscan.model.Signature;
import ru.sigscan.service.FileScanner;
import ru.sigscan.service.SignatureDatabase;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Главное окно приложения «Поиск исполняемых файлов по сигнатуре».
 */
public class MainApp extends Application {

    private static final Logger LOG = LogManager.getLogger(MainApp.class);
    private static final String DB_PROPERTY = "sigscan.db";
    private static final String DEFAULT_DB_PATH = "data/signatures.txt";

    private final FileScanner scanner = new FileScanner();
    private SignaturePanel signaturePanel;
    private ScanControlPanel controls;
    private ResultsPanel resultsPanel;
    private ScanTask currentTask;

    /**
     * Строит интерфейс и показывает окно.
     *
     * @param stage главная сцена
     */
    @Override
    public void start(Stage stage) {
        SignatureDatabase database = new SignatureDatabase(Path.of(System.getProperty(DB_PROPERTY, DEFAULT_DB_PATH)));
        try {
            database.load();
        } catch (IOException e) {
            LOG.error("Не удалось загрузить базу сигнатур", e);
            showFatalError("Не удалось загрузить базу сигнатур: " + e.getMessage());
            return;
        }
        signaturePanel = new SignaturePanel(database);
        controls = new ScanControlPanel();
        resultsPanel = new ResultsPanel();
        controls.setOnStart(this::startScan);
        controls.setOnStop(this::stopScan);

        BorderPane root = new BorderPane();
        root.setTop(controls);
        root.setLeft(signaturePanel);
        root.setCenter(resultsPanel);
        root.setPadding(new Insets(10));
        stage.setTitle("Поиск исполняемых файлов по сигнатуре");
        stage.setScene(new Scene(root, 1360, 780));
        stage.show();
        LOG.info("Приложение запущено");
    }

    /**
     * Останавливает фоновый поиск при закрытии окна.
     */
    @Override
    public void stop() {
        if (currentTask != null) {
            currentTask.cancel();
        }
        LOG.info("Приложение закрыто");
    }

    /**
     * Проверяет параметры и запускает поиск.
     */
    private void startScan() {
        controls.clearError();
        buildRequest().ifPresent(this::runScan);
    }

    /**
     * Собирает запрос из введённых пользователем данных.
     *
     * @return запрос или пустой {@link Optional}, если данные некорректны (ошибка уже показана)
     */
    private Optional<ScanRequest> buildRequest() {
        String text = controls.getPath().trim();
        if (text.isEmpty()) {
            controls.showError("Укажите путь поиска");
            return Optional.empty();
        }
        List<Signature> selected = signaturePanel.getCheckedSignatures();
        if (selected.isEmpty()) {
            controls.showError("Отметьте хотя бы одну сигнатуру в таблице слева");
            return Optional.empty();
        }
        try {
            return Optional.of(new ScanRequest(Path.of(text), selected, controls.isRecursive()));
        } catch (InvalidPathException e) {
            controls.showError("Некорректный путь: " + e.getReason());
            return Optional.empty();
        }
    }

    /**
     * Запускает фоновую задачу поиска.
     *
     * @param request параметры поиска
     */
    private void runScan(ScanRequest request) {
        resultsPanel.clear();
        controls.setRunning(true);
        ScanTask task = new ScanTask(scanner, request, resultsPanel::addResult);
        controls.statusProperty().bind(task.messageProperty());
        task.setOnSucceeded(e -> finishScan(task.getValue().describe()));
        task.setOnCancelled(e -> finishScan("Поиск остановлен. Найдено файлов: " + resultsPanel.size()));
        task.setOnFailed(e -> failScan(task.getException()));
        currentTask = task;
        Thread thread = new Thread(task, "scanner");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Просит остановить текущий поиск.
     */
    private void stopScan() {
        if (currentTask != null) {
            currentTask.cancel();
        }
    }

    /**
     * Возвращает интерфейс в состояние ожидания и показывает итог.
     *
     * @param statusText итоговая строка состояния
     */
    private void finishScan(String statusText) {
        controls.statusProperty().unbind();
        controls.setStatus(statusText);
        controls.setRunning(false);
    }

    /**
     * Обрабатывает аварийное завершение поиска.
     *
     * @param error причина
     */
    private void failScan(Throwable error) {
        finishScan("Поиск не выполнен");
        if (error instanceof InvalidScanRequestException) {
            controls.showError(error.getMessage());
            return;
        }
        LOG.error("Поиск завершился ошибкой", error);
        controls.showError("Ошибка поиска: " + error.getMessage());
    }

    /**
     * Показывает окно с критической ошибкой и закрывает приложение.
     *
     * @param message текст ошибки
     */
    private void showFatalError(String message) {
        new Alert(Alert.AlertType.ERROR, message).showAndWait();
        Platform.exit();
    }
}
