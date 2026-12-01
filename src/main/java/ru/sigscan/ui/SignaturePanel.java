package ru.sigscan.ui;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sigscan.exception.InvalidSignatureException;
import ru.sigscan.model.Signature;
import ru.sigscan.service.SignatureDatabase;
import ru.sigscan.service.SignatureParser;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Левая панель: таблица сигнатур с флажками выбора и форма пополнения базы.
 */
public class SignaturePanel extends VBox {

    private static final Logger LOG = LogManager.getLogger(SignaturePanel.class);
    private static final String ERROR_STYLE = "-fx-text-fill: #c62828; -fx-font-weight: bold;";
    private static final String OK_STYLE = "-fx-text-fill: #2e7d32; -fx-font-weight: bold;";

    private final SignatureDatabase database;
    private final ObservableList<SignatureRow> rows = FXCollections.observableArrayList();
    private final TableView<SignatureRow> table = new TableView<>(rows);
    private final TextField nameField = new TextField();
    private final TextField offsetField = new TextField("0");
    private final TextField patternField = new TextField();
    private final TextField extensionsField = new TextField();
    private final TextField descriptionField = new TextField();
    private final Label messageLabel = new Label();

    /**
     * Создаёт панель и заполняет таблицу сигнатурами из базы.
     *
     * @param database база сигнатур
     */
    public SignaturePanel(SignatureDatabase database) {
        super(8);
        this.database = database;
        buildTable();
        assignIds();
        getChildren().addAll(new Label("База сигнатур (отметьте, по каким искать):"),
                table, buildButtons(), buildForm(), messageLabel);
        messageLabel.setWrapText(true);
        messageLabel.setMinHeight(Region.USE_PREF_SIZE);
        setPadding(new Insets(0, 10, 0, 0));
        setPrefWidth(600);
        rows.setAll(database.getAll().stream().map(SignatureRow::new).toList());
    }

    /**
     * Сигнатуры, отмеченные флажками.
     *
     * @return список отмеченных сигнатур
     */
    public List<Signature> getCheckedSignatures() {
        return rows.stream().filter(SignatureRow::isSelected).map(SignatureRow::getSignature).toList();
    }

    /**
     * Настраивает таблицу сигнатур.
     */
    private void buildTable() {
        TableColumn<SignatureRow, Boolean> check = new TableColumn<>("✓");
        check.setCellValueFactory(cell -> cell.getValue().selectedProperty());
        check.setCellFactory(CheckBoxTableCell.forTableColumn(check));
        check.setPrefWidth(36);
        check.setEditable(true);
        table.setEditable(true);
        table.getColumns().add(check);
        table.getColumns().add(TableColumns.<SignatureRow>text("Имя", 215,
                row -> row.getSignature().getName()));
        table.getColumns().add(TableColumns.<SignatureRow>text("Смещ.", 45,
                row -> String.valueOf(row.getSignature().getOffset())));
        table.getColumns().add(TableColumns.<SignatureRow>text("Шаблон (HEX)", 190,
                row -> row.getSignature().getHexPattern()));
        table.getColumns().add(TableColumns.<SignatureRow>text("Расширения", 90,
                row -> String.join(", ", row.getSignature().getExtensions())));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(table, Priority.ALWAYS);
    }

    /**
     * Назначает идентификаторы элементам.
     */
    private void assignIds() {
        table.setId("signatureTable");
        nameField.setId("sigName");
        offsetField.setId("sigOffset");
        patternField.setId("sigPattern");
        extensionsField.setId("sigExtensions");
        descriptionField.setId("sigDescription");
        messageLabel.setId("sigMessage");
    }

    /**
     * Строит ряд кнопок управления таблицей.
     *
     * @return ряд кнопок
     */
    private HBox buildButtons() {
        Button selectAll = new Button("Отметить все");
        Button clearAll = new Button("Снять отметки");
        Button delete = new Button("Удалить выбранную");
        delete.setId("deleteSignatureButton");
        selectAll.setOnAction(e -> rows.forEach(r -> r.setSelected(true)));
        clearAll.setOnAction(e -> rows.forEach(r -> r.setSelected(false)));
        delete.setOnAction(e -> deleteSelected());
        return new HBox(8, selectAll, clearAll, delete);
    }

    /**
     * Строит форму добавления новой сигнатуры.
     *
     * @return форма
     */
    private GridPane buildForm() {
        patternField.setPromptText("например: 4D 5A ?? 00  (?? — любой байт)");
        extensionsField.setPromptText("например: exe, dll");
        offsetField.setPromptText("0 или 0x3C");
        Button add = new Button("Добавить в базу");
        add.setId("addSignatureButton");
        add.setOnAction(e -> addSignature());

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        addRow(grid, 0, "Имя:", nameField);
        addRow(grid, 1, "Смещение:", offsetField);
        addRow(grid, 2, "Шаблон HEX:", patternField);
        addRow(grid, 3, "Расширения:", extensionsField);
        addRow(grid, 4, "Описание:", descriptionField);
        grid.add(add, 1, 5);
        return grid;
    }

    /**
     * Добавляет в сетку строку «подпись — поле».
     *
     * @param grid  сетка
     * @param row   номер строки
     * @param label подпись
     * @param field поле ввода
     */
    private void addRow(GridPane grid, int row, String label, TextField field) {
        grid.add(new Label(label), 0, row);
        grid.add(field, 1, row);
        GridPane.setHgrow(field, Priority.ALWAYS);
    }

    /**
     * Создаёт сигнатуру из формы, сохраняет её в базе и показывает в таблице.
     */
    private void addSignature() {
        try {
            Signature signature = SignatureParser.create(nameField.getText(), offsetField.getText(),
                    patternField.getText(), extensionsField.getText(), descriptionField.getText());
            database.add(signature);
            rows.add(new SignatureRow(signature));
            clearForm();
            showMessage("Сигнатура «" + signature.getName() + "» добавлена в базу", false);
        } catch (InvalidSignatureException e) {
            showMessage(e.getMessage(), true);
        } catch (IOException e) {
            LOG.error("Не удалось сохранить базу сигнатур", e);
            showMessage("Не удалось сохранить базу: " + e.getMessage(), true);
        }
    }

    /**
     * Удаляет сигнатуру, выделенную в таблице, после подтверждения.
     */
    private void deleteSelected() {
        SignatureRow row = table.getSelectionModel().getSelectedItem();
        if (row == null) {
            showMessage("Выделите строку в таблице, чтобы удалить сигнатуру", true);
            return;
        }
        if (!confirmDelete(row.getSignature())) {
            return;
        }
        try {
            database.remove(row.getSignature().getName());
            rows.remove(row);
            showMessage("Сигнатура «" + row.getSignature().getName() + "» удалена", false);
        } catch (IOException e) {
            LOG.error("Не удалось сохранить базу после удаления", e);
            showMessage("Не удалось сохранить базу: " + e.getMessage(), true);
        }
    }

    /**
     * Запрашивает подтверждение удаления.
     *
     * @param signature удаляемая сигнатура
     * @return {@code true}, если пользователь согласился
     */
    private boolean confirmDelete(Signature signature) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Удалить сигнатуру «" + signature.getName() + "» из базы?", ButtonType.YES, ButtonType.NO);
        alert.setHeaderText(null);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.filter(type -> type == ButtonType.YES).isPresent();
    }

    /**
     * Очищает поля формы после успешного добавления.
     */
    private void clearForm() {
        nameField.clear();
        offsetField.setText("0");
        patternField.clear();
        extensionsField.clear();
        descriptionField.clear();
    }

    /**
     * Показывает сообщение под формой.
     *
     * @param text    текст сообщения
     * @param isError {@code true} — красный цвет, иначе зелёный
     */
    private void showMessage(String text, boolean isError) {
        messageLabel.setText(text);
        messageLabel.setStyle(isError ? ERROR_STYLE : OK_STYLE);
    }
}
