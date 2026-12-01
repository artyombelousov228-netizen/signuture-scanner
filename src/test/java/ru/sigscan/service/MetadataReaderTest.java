package ru.sigscan.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.sigscan.model.ExtensionCheck;
import ru.sigscan.model.FileMetadata;
import ru.sigscan.model.Signature;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MetadataReaderTest {

    @TempDir
    Path dir;

    private final MetadataReader reader = new MetadataReader();

    @Test
    void computesKnownSha256() throws IOException {
        Path file = dir.resolve("abc.txt");
        Files.write(file, "abc".getBytes(StandardCharsets.US_ASCII));
        FileMetadata meta = reader.read(file, null);
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", meta.sha256());
        assertEquals(3, meta.size());
        assertEquals("61 62 63", meta.headerHex());
    }

    @Test
    void emptyFileHasMarker() throws IOException {
        Path file = dir.resolve("empty");
        Files.write(file, new byte[0]);
        assertEquals("(файл пуст)", reader.read(file, null).headerHex());
    }

    @Test
    void extensionParsing() {
        assertEquals("exe", MetadataReader.extensionOf(Path.of("C:/x/Prog.EXE")));
        assertEquals("", MetadataReader.extensionOf(Path.of("Makefile")));
        assertEquals("", MetadataReader.extensionOf(Path.of(".hidden")));
        assertEquals("gz", MetadataReader.extensionOf(Path.of("a.tar.gz")));
    }

    @Test
    void extensionCheckVariants() {
        Signature s = SignatureParser.create("MZ", "0", "4D 5A", "exe,dll", "");
        Signature noExt = SignatureParser.create("Any", "0", "01", "", "");
        assertEquals(ExtensionCheck.MATCH, MetadataReader.checkExtension("exe", s));
        assertEquals(ExtensionCheck.MISMATCH, MetadataReader.checkExtension("jpg", s));
        assertEquals(ExtensionCheck.NO_EXTENSION, MetadataReader.checkExtension("", s));
        assertEquals(ExtensionCheck.UNKNOWN, MetadataReader.checkExtension("exe", noExt));
        assertEquals(ExtensionCheck.UNKNOWN, MetadataReader.checkExtension("exe", null));
    }

    @Test
    void displayMapContainsSignatureWarningForDisguisedFile() throws IOException {
        Path file = dir.resolve("photo.jpg");
        Files.write(file, new byte[]{0x4D, 0x5A, 0});
        Signature s = SignatureParser.create("MZ", "0", "4D 5A", "exe", "Windows");
        Map<String, String> map = reader.read(file, s).toDisplayMap();
        assertEquals("photo.jpg", map.get("Имя файла"));
        assertTrue(map.get("Проверка расширения").contains("ВНИМАНИЕ"));
        assertTrue(map.containsKey("SHA-256"));
    }

    @Test
    void missingFileThrows() {
        assertThrows(IOException.class, () -> reader.read(dir.resolve("none"), null));
    }
}
