package ru.sigscan.ui;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Orientation;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sigscan.model.ScanResult;
import ru.sigscan.service.MetadataReader;
import ru.sigscan.util.SizeFormatter;

import java.util.List;
import java.util.Map;

/**
 * Центральная панель: таблица найденных файлов и таблица метаданных выбранного файла.
 */
public class ResultsPanel extends VBox {

    private static final Logger LOG = LogManager.getLogger(ResultsPanel.class);

    private final MetadataReader metadataReader = new MetadataReader();
    private final ObservableList<ScanResult> results = FXCollections.observableArrayList();
    private final ObservableList<Map.Entry<String, String>> metadataRows = FXCollections.observableArrayList();
    private final TableView<ScanResult> resultsTable = new TableView<>(results);
    private final TableView<Map.Entry<String, String>> metadataTable = new TableView<>(metadataRows);
    private Task<Map<String, String>> metadataTask;

    /**
     * Создаёт панель результатов.
     */
    public ResultsPanel() {
        super(6);
        resultsTable.setId("resultsTable");
        metadataTable.setId("metadataTable");
        buildResultsTable();
        buildMetadataTable();

        Label count = new Label();
        count.setId("countLabel");
        count.textProperty().bind(Bindings.size(results).asString("Найденные файлы: %d"));

        SplitPane split = new SplitPane(resultsTable, metadataTable);
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.38);
        VBox.setVgrow(split, Priority.ALWAYS);
        getChildren().addAll(count, split);

        resultsTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, old, selected) -> showMetadata(selected));
    }

    /**
     * Добавляет найденный файл в таблицу.
     *
     * @param result найденный файл
     */
    public void addResult(ScanResult result) {
        results.add(result);
    }

    /**
     * Очищает результаты и метаданные.
     */
    public void clear() {
        results.clear();
        metadataRows.clear();
    }

    /**
     * Количество найденных файлов в таблице.
     *
     * @return число строк
     */
    public int size() {
        return results.size();
    }

    /**
     * Настраивает таблицу найденных файлов.
     */
    private void buildResultsTable() {
        resultsTable.getColumns().add(TableColumns.<ScanResult>text("Файл", 170, ScanResult::fileName));
        resultsTable.getColumns().add(TableColumns.<ScanResult>text("Сигнатура", 170, r -> r.signature().getName()));
        resultsTable.getColumns().add(buildSizeColumn());
        resultsTable.getColumns().add(TableColumns.<ScanResult>text("Путь", 400, r -> r.path().toString()));
        resultsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        resultsTable.setPlaceholder(new Label("Совпадений пока нет. Выберите путь и нажмите «Начать поиск»."));
    }

    /**
     * Создаёт столбец размера с правильной числовой сортировкой.
     *
     * @return столбец размера
     */
    private TableColumn<ScanResult, Long> buildSizeColumn() {
        TableColumn<ScanResult, Long> column = new TableColumn<>("Размер");
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().size()));
        column.setCellFactory(col -> new TableCell<>() {
            /**
             * Показывает размер в читаемом виде.
             *
             * @param item  размер в байтах
             * @param empty пустая ли ячейка
             */
            @Override
            protected void updateItem(Long item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : SizeFormatter.humanReadable(item));
            }
        });
        column.setPrefWidth(80);
        return column;
    }

    /**
     * Настраивает таблицу метаданных.
     */
    private void buildMetadataTable() {
        TableColumn<Map.Entry<String, String>, String> property = new TableColumn<>("Свойство");
        property.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getKey()));
        property.setPrefWidth(170);
        TableColumn<Map.Entry<String, String>, String> value = new TableColumn<>("Значение");
        value.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getValue()));
        value.setPrefWidth(600);
        metadataTable.getColumns().add(property);
        metadataTable.getColumns().add(value);
        metadataTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        metadataTable.setPlaceholder(new Label("Выберите файл в таблице, чтобы увидеть его метаданные"));
    }

    /**
     * Загружает метаданные выбранного файла в фоновом потоке.
     *
     * @param selected выбранный результат (может быть {@code null})
     */
    private void showMetadata(ScanResult selected) {
        if (metadataTask != null) {
            metadataTask.cancel(true);
        }
        if (selected == null) {
            metadataRows.clear();
            return;
        }
        metadataRows.setAll(List.of(Map.entry("Состояние", "Чтение метаданных…")));
        metadataTask = createMetadataTask(selected);
        Thread thread = new Thread(metadataTask, "metadata-reader");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Создаёт задачу чтения метаданных.
     *
     * @param selected выбранный результат
     * @return готовая к запуску задача
     */
    private Task<Map<String, String>> createMetadataTask(ScanResult selected) {
        Task<Map<String, String>> task = new Task<>() {
            /**
             * Читает метаданные в фоновом потоке.
             *
             * @return таблица «свойство — значение»
             * @throws Exception если файл недоступен
             */
            @Override
            protected Map<String, String> call() throws Exception {
                return metadataReader.read(selected.path(), selected.signature()).toDisplayMap();
            }
        };
        task.setOnSucceeded(e -> metadataRows.setAll(List.copyOf(task.getValue().entrySet())));
        task.setOnFailed(e -> {
            LOG.warn("Метаданные {} не прочитаны: {}", selected.path(), task.getException().toString());
            metadataRows.setAll(List.of(Map.entry("Ошибка",
                    "Не удалось прочитать файл: " + task.getException().getMessage())));
        });
        return task;
    }
}
