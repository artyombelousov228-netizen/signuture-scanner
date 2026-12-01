package ru.sigscan.exception;

/**
 * Ошибка параметров поиска: путь не существует, недоступен
 * или не выбрано ни одной сигнатуры.
 */
public class InvalidScanRequestException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение с понятным пользователю сообщением.
     *
     * @param message описание ошибки
     */
    public InvalidScanRequestException(String message) {
        super(message);
    }
}
