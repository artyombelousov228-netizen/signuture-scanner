package ru.sigscan.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.sigscan.exception.InvalidSignatureException;
import ru.sigscan.model.Signature;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SignatureDatabaseTest {

    @TempDir
    Path dir;

    private SignatureDatabase newDb() {
        return new SignatureDatabase(dir.resolve("data").resolve("sigs.txt"));
    }

    @Test
    void firstLoadCreatesFileWithDefaults() throws IOException {
        SignatureDatabase db = newDb();
        db.load();
        assertFalse(db.getAll().isEmpty());
        assertTrue(Files.exists(dir.resolve("data").resolve("sigs.txt")));
        assertTrue(db.findByName("linux elf").isPresent());
    }

    @Test
    void addedSignatureSurvivesReload() throws IOException {
        SignatureDatabase db = newDb();
        db.load();
        db.add(SignatureParser.create("Custom", "2", "AB CD", "cst", "тест"));

        SignatureDatabase reloaded = newDb();
        reloaded.load();
        Signature s = reloaded.findByName("Custom").orElseThrow();
        assertEquals(2, s.getOffset());
        assertEquals("AB CD", s.getHexPattern());
        assertEquals("тест", s.getDescription());
    }

    @Test
    void duplicateNameIsRejected() throws IOException {
        SignatureDatabase db = newDb();
        db.load();
        Signature duplicate = SignatureParser.create("LINUX ELF", "0", "01", "", "");
        assertThrows(InvalidSignatureException.class, () -> db.add(duplicate));
    }

    @Test
    void removeDeletesAndPersists() throws IOException {
        SignatureDatabase db = newDb();
        db.load();
        assertTrue(db.remove("WebAssembly"));
        assertFalse(db.remove("WebAssembly"));

        SignatureDatabase reloaded = newDb();
        reloaded.load();
        assertTrue(reloaded.findByName("WebAssembly").isEmpty());
    }

    @Test
    void brokenAndDuplicateLinesAreSkipped() throws IOException {
        Path file = dir.resolve("broken.txt");
        Files.write(file, List.of(
                "# комментарий",
                "",
                "Good|0|4D 5A|exe|ok",
                "Broken line without separators",
                "BadHex|0|ZZ|exe|x",
                "good|0|01 02||duplicate by name"), StandardCharsets.UTF_8);
        SignatureDatabase db = new SignatureDatabase(file);
        db.load();
        assertEquals(1, db.getAll().size());
        assertEquals("4D 5A", db.getAll().get(0).getHexPattern());
    }
}
