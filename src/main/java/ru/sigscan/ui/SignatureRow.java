package ru.sigscan.ui;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import ru.sigscan.model.Signature;

/**
 * Строка таблицы сигнатур: сигнатура и признак «участвует в поиске».
 */
public final class SignatureRow {

    private final Signature signature;
    private final BooleanProperty selected = new SimpleBooleanProperty(true);

    /**
     * Создаёт строку; по умолчанию сигнатура отмечена.
     *
     * @param signature сигнатура
     */
    public SignatureRow(Signature signature) {
        this.signature = signature;
    }

    /**
     * Сигнатура строки.
     *
     * @return сигнатура
     */
    public Signature getSignature() {
        return signature;
    }

    /**
     * Свойство для привязки флажка в таблице.
     *
     * @return свойство «отмечено»
     */
    public BooleanProperty selectedProperty() {
        return selected;
    }

    /**
     * Отмечена ли сигнатура для поиска.
     *
     * @return {@code true}, если отмечена
     */
    public boolean isSelected() {
        return selected.get();
    }

    /**
     * Устанавливает отметку.
     *
     * @param value новое значение
     */
    public void setSelected(boolean value) {
        selected.set(value);
    }
}
