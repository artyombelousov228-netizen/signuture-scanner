package ru.sigscan.ui;

import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.io.File;

/**
 * Верхняя панель: путь поиска, параметры, кнопки запуска и остановки, строка состояния.
 */
public class ScanControlPanel extends VBox {

    private final TextField pathField = new TextField(System.getProperty("user.home"));
    private final CheckBox recursiveCheck = new CheckBox("Включая вложенные папки");
    private final Button browseButton = new Button("Обзор…");
    private final Button startButton = new Button("Начать поиск");
    private final Button stopButton = new Button("Остановить");
    private final Label errorLabel = new Label();
    private final Label statusLabel = new Label("Готов к работе");
    private final ProgressBar progressBar = new ProgressBar(0);

    /**
     * Создаёт и компонует панель.
     */
    public ScanControlPanel() {
        super(6);
        assignIds();
        configureControls();
        getChildren().addAll(buildPathRow(), buildStatusRow(), errorLabel);
        setPadding(new Insets(0, 0, 8, 0));
    }

    /**
     * Назначает идентификаторы элементам (для стилей и автоматизации).
     */
    private void assignIds() {
        pathField.setId("pathField");
        recursiveCheck.setId("recursiveCheck");
        startButton.setId("startButton");
        stopButton.setId("stopButton");
        errorLabel.setId("scanErrorLabel");
        statusLabel.setId("statusLabel");
    }

    /**
     * Настраивает начальные значения и обработчики элементов.
     */
    private void configureControls() {
        recursiveCheck.setSelected(true);
        stopButton.setDisable(true);
        progressBar.setPrefWidth(180);
        statusLabel.setMaxWidth(Double.MAX_VALUE);
        errorLabel.setStyle("-fx-text-fill: #c62828; -fx-font-weight: bold;");
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
        browseButton.setOnAction(e -> chooseDirectory());
        startButton.setDefaultButton(true);
    }

    /**
     * Строит строку выбора пути и кнопок.
     *
     * @return готовая строка
     */
    private HBox buildPathRow() {
        HBox.setHgrow(pathField, Priority.ALWAYS);
        HBox row = new HBox(8, new Label("Путь поиска:"), pathField, browseButton,
                recursiveCheck, startButton, stopButton);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * Строит строку с индикатором и текстом состояния.
     *
     * @return готовая строка
     */
    private HBox buildStatusRow() {
        HBox.setHgrow(statusLabel, Priority.ALWAYS);
        HBox row = new HBox(10, progressBar, statusLabel);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * Открывает системный диалог выбора папки и подставляет результат в поле пути.
     */
    private void chooseDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Выберите папку для поиска");
        File initial = new File(pathField.getText().trim());
        if (initial.isDirectory()) {
            chooser.setInitialDirectory(initial);
        }
        File selected = chooser.showDialog(getScene().getWindow());
        if (selected != null) {
            pathField.setText(selected.getAbsolutePath());
        }
    }

    /**
     * Путь, введённый пользователем.
     *
     * @return текст поля пути
     */
    public String getPath() {
        return pathField.getText();
    }

    /**
     * Нужно ли обходить вложенные папки.
     *
     * @return {@code true}, если флажок отмечен
     */
    public boolean isRecursive() {
        return recursiveCheck.isSelected();
    }

    /**
     * Задаёт обработчик кнопки «Начать поиск».
     *
     * @param action действие
     */
    public void setOnStart(Runnable action) {
        startButton.setOnAction(e -> action.run());
    }

    /**
     * Задаёт обработчик кнопки «Остановить».
     *
     * @param action действие
     */
    public void setOnStop(Runnable action) {
        stopButton.setOnAction(e -> action.run());
    }

    /**
     * Показывает сообщение об ошибке красным цветом.
     *
     * @param message текст ошибки
     */
    public void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setManaged(true);
        errorLabel.setVisible(true);
    }

    /**
     * Скрывает сообщение об ошибке.
     */
    public void clearError() {
        errorLabel.setText("");
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
    }

    /**
     * Свойство текста состояния (к нему привязывается прогресс задачи).
     *
     * @return свойство текста
     */
    public StringProperty statusProperty() {
        return statusLabel.textProperty();
    }

    /**
     * Устанавливает текст состояния (только когда он не привязан к задаче).
     *
     * @param text текст состояния
     */
    public void setStatus(String text) {
        statusLabel.setText(text);
    }

    /**
     * Переключает панель между режимами «поиск идёт» и «ожидание».
     *
     * @param running {@code true}, если поиск выполняется
     */
    public void setRunning(boolean running) {
        startButton.setDisable(running);
        stopButton.setDisable(!running);
        pathField.setDisable(running);
        browseButton.setDisable(running);
        recursiveCheck.setDisable(running);
        progressBar.setProgress(running ? ProgressIndicator.INDETERMINATE_PROGRESS : 0);
    }
}
