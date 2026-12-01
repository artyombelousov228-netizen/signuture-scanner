package ru.sigscan;

import javafx.application.Application;
import ru.sigscan.ui.MainApp;

/**
 * Точка входа приложения. Отдельный класс (не наследник {@link Application}) нужен,
 * чтобы JavaFX-приложение запускалось из «толстого» jar-файла командой {@code java -jar}.
 */
public final class Launcher {

    /**
     * Служебный класс: создавать экземпляры не нужно.
     */
    private Launcher() {
    }

    /**
     * Запускает графический интерфейс.
     *
     * @param args аргументы командной строки (не используются)
     */
    public static void main(String[] args) {
        Application.launch(MainApp.class, args);
    }
}
