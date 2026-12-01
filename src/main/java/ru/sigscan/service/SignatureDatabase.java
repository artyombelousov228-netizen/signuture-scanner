package ru.sigscan.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.sigscan.exception.InvalidSignatureException;
import ru.sigscan.model.Signature;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * База сигнатур, хранящаяся в текстовом файле (UTF-8, одна сигнатура в строке).
 * При первом запуске файл создаётся из набора сигнатур по умолчанию.
 */
public class SignatureDatabase {

    private static final Logger LOG = LogManager.getLogger(SignatureDatabase.class);
    private static final String DEFAULTS_RESOURCE = "/default-signatures.txt";
    private static final String FILE_HEADER =
            "# База сигнатур. Формат: имя|смещение|шаблон (HEX, ?? - любой байт)|расширения|описание";

    private final Path storage;
    private final List<Signature> signatures = new ArrayList<>();

    /**
     * Создаёт базу, привязанную к файлу.
     *
     * @param storage путь к файлу базы (создаётся при первом {@link #load()})
     */
    public SignatureDatabase(Path storage) {
        this.storage = storage;
    }

    /**
     * Загружает сигнатуры из файла. Если файла нет — создаёт его из набора по умолчанию.
     * Некорректные и повторяющиеся строки пропускаются с записью в журнал.
     *
     * @throws IOException если файл не удалось прочитать или создать
     */
    public void load() throws IOException {
        signatures.clear();
        if (Files.notExists(storage)) {
            LOG.info("Файл базы {} не найден, создаётся из набора по умолчанию", storage);
            signatures.addAll(parseLines(readDefaults()));
            save();
            return;
        }
        signatures.addAll(parseLines(Files.readAllLines(storage, StandardCharsets.UTF_8)));
        LOG.info("Загружено сигнатур: {} (файл {})", signatures.size(), storage);
    }

    /**
     * Читает набор сигнатур по умолчанию из ресурсов приложения.
     *
     * @return строки ресурса
     * @throws IOException если ресурс отсутствует в jar-файле
     */
    private List<String> readDefaults() throws IOException {
        try (InputStream in = SignatureDatabase.class.getResourceAsStream(DEFAULTS_RESOURCE)) {
            if (in == null) {
                throw new IOException("В приложении отсутствует ресурс " + DEFAULTS_RESOURCE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }

    /**
     * Превращает строки файла в сигнатуры, пропуская пустые, комментарии,
     * некорректные строки и повторы имён.
     *
     * @param lines строки файла
     * @return список корректных сигнатур
     */
    private List<Signature> parseLines(List<String> lines) {
        Set<String> seen = new HashSet<>();
        return IntStream.range(0, lines.size())
                .filter(i -> isDataLine(lines.get(i)))
                .mapToObj(i -> tryParse(lines.get(i), i + 1))
                .flatMap(Optional::stream)
                .filter(signature -> isNew(seen, signature))
                .toList();
    }

    /**
     * Является ли строка описанием сигнатуры (не пустая и не комментарий).
     *
     * @param line строка файла
     * @return {@code true} для строк с данными
     */
    private static boolean isDataLine(String line) {
        String trimmed = line.trim();
        return !trimmed.isEmpty() && !trimmed.startsWith("#");
    }

    /**
     * Разбирает строку, а при ошибке пишет предупреждение и возвращает пустой результат.
     *
     * @param line     строка файла
     * @param lineNumber номер строки (для журнала)
     * @return сигнатура или пустой {@link Optional}
     */
    private Optional<Signature> tryParse(String line, int lineNumber) {
        try {
            return Optional.of(SignatureParser.parseLine(line));
        } catch (InvalidSignatureException e) {
            LOG.warn("Строка {} файла {} пропущена: {}", lineNumber, storage, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Запоминает имя сигнатуры и сообщает, встречалось ли оно раньше.
     *
     * @param seen      уже встреченные имена
     * @param signature проверяемая сигнатура
     * @return {@code true}, если имя встретилось впервые
     */
    private boolean isNew(Set<String> seen, Signature signature) {
        boolean isNew = seen.add(signature.key());
        if (!isNew) {
            LOG.warn("Повтор сигнатуры «{}» пропущен", signature.getName());
        }
        return isNew;
    }

    /**
     * Сохраняет все сигнатуры в файл базы.
     *
     * @throws IOException если запись не удалась
     */
    public void save() throws IOException {
        Path parent = storage.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        List<String> lines = new ArrayList<>();
        lines.add(FILE_HEADER);
        signatures.stream().map(SignatureParser::formatLine).forEach(lines::add);
        Files.write(storage, lines, StandardCharsets.UTF_8);
        LOG.debug("База сохранена: {} сигнатур", signatures.size());
    }

    /**
     * Добавляет сигнатуру и сразу сохраняет базу.
     *
     * @param signature новая сигнатура
     * @throws InvalidSignatureException если сигнатура с таким именем уже есть
     * @throws IOException               если базу не удалось сохранить (добавление откатывается)
     */
    public void add(Signature signature) throws IOException {
        if (findByName(signature.getName()).isPresent()) {
            throw new InvalidSignatureException("Сигнатура с именем «" + signature.getName() + "» уже есть в базе");
        }
        signatures.add(signature);
        try {
            save();
        } catch (IOException e) {
            signatures.remove(signature);
            throw e;
        }
        LOG.info("Добавлена сигнатура «{}» [{}] со смещением {}",
                signature.getName(), signature.getHexPattern(), signature.getOffset());
    }

    /**
     * Удаляет сигнатуру по имени и сохраняет базу.
     *
     * @param name имя сигнатуры (без учёта регистра)
     * @return {@code true}, если сигнатура была найдена и удалена
     * @throws IOException если базу не удалось сохранить (удаление откатывается)
     */
    public boolean remove(String name) throws IOException {
        Optional<Signature> found = findByName(name);
        if (found.isEmpty()) {
            return false;
        }
        int index = signatures.indexOf(found.get());
        signatures.remove(index);
        try {
            save();
        } catch (IOException e) {
            signatures.add(index, found.get());
            throw e;
        }
        LOG.info("Удалена сигнатура «{}»", name);
        return true;
    }

    /**
     * Ищет сигнатуру по имени без учёта регистра.
     *
     * @param name имя
     * @return найденная сигнатура или пустой {@link Optional}
     */
    public Optional<Signature> findByName(String name) {
        String key = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        return signatures.stream().filter(s -> s.key().equals(key)).findFirst();
    }

    /**
     * Все сигнатуры базы.
     *
     * @return неизменяемая копия списка
     */
    public List<Signature> getAll() {
        return List.copyOf(signatures);
    }
}
