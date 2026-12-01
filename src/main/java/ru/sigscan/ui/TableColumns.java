package ru.sigscan.ui;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.TableColumn;

import java.util.function.Function;

/**
 * Фабрика текстовых столбцов таблиц.
 */
final class TableColumns {

    /**
     * Служебный класс: создавать экземпляры не нужно.
     */
    private TableColumns() {
    }

    /**
     * Создаёт столбец, отображающий текст, полученный из строки таблицы.
     *
     * @param title заголовок
     * @param width предпочтительная ширина
     * @param text  функция получения текста
     * @param <T>   тип строки таблицы
     * @return столбец
     */
    static <T> TableColumn<T, String> text(String title, double width, Function<T, String> text) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setPrefWidth(width);
        return column;
    }
}
