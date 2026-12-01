package ru.sigscan.exception;

/**
 * Ошибка в описании сигнатуры: неверный HEX-шаблон, смещение, имя
 * или повторяющееся имя в базе.
 */
public class InvalidSignatureException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    /**
     * Создаёт исключение с понятным пользователю сообщением.
     *
     * @param message описание ошибки
     */
    public InvalidSignatureException(String message) {
        super(message);
    }
}
