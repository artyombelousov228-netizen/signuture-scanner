package ru.sigscan.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.sigscan.exception.InvalidScanRequestException;
import ru.sigscan.model.ScanRequest;
import ru.sigscan.model.ScanResult;
import ru.sigscan.model.ScanSummary;
import ru.sigscan.model.Signature;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class FileScannerTest {

    @TempDir
    Path root;

    private final FileScanner scanner = new FileScanner();
    private Signature mz;
    private Signature elf;

    @BeforeEach
    void setUp() throws IOException {
        mz = SignatureParser.create("MZ", "0", "4D 5A", "exe", "");
        elf = SignatureParser.create("ELF", "0", "7F 45 4C 46", "elf", "");
        Files.write(root.resolve("program.exe"), new byte[]{0x4D, 0x5A, 0, 0});
        Files.write(root.resolve("disguised.jpg"), new byte[]{0x4D, 0x5A, 1, 1});
        Files.write(root.resolve("notes.txt"), "plain text".getBytes());
        Files.write(root.resolve("empty.bin"), new byte[0]);
        Path sub = Files.createDirectory(root.resolve("sub"));
        Files.write(sub.resolve("tool"), new byte[]{0x7F, 0x45, 0x4C, 0x46, 2});
    }

    private List<ScanResult> run(boolean recursive, Signature... signatures) throws IOException {
        List<ScanResult> found = new ArrayList<>();
        scanner.scan(new ScanRequest(root, List.of(signatures), recursive), new ScanListener() {
            @Override
            public void onMatch(ScanResult result) {
                found.add(result);
            }
        }, () -> false);
        return found;
    }

    @Test
    void findsFilesByContentNotByExtension() throws IOException {
        List<String> names = run(true, mz).stream().map(ScanResult::fileName).sorted().toList();
        assertEquals(List.of("disguised.jpg", "program.exe"), names);
    }

    @Test
    void searchesSubfoldersWhenRecursive() throws IOException {
        assertEquals(List.of("tool"), run(true, elf).stream().map(ScanResult::fileName).toList());
    }

    @Test
    void ignoresSubfoldersWhenNotRecursive() throws IOException {
        assertTrue(run(false, elf).isEmpty());
        assertEquals(2, run(false, mz).size());
    }

    @Test
    void severalSignaturesGiveAllMatches() throws IOException {
        assertEquals(3, run(true, mz, elf).size());
    }

    @Test
    void summaryCountsFiles() throws IOException {
        ScanSummary summary = scanner.scan(new ScanRequest(root, List.of(mz), true), new ScanListener() {
        }, () -> false);
        assertEquals(5, summary.filesScanned());
        assertEquals(2, summary.matches());
        assertFalse(summary.cancelled());
    }

    @Test
    void cancellationStopsScan() throws IOException {
        ScanSummary summary = scanner.scan(new ScanRequest(root, List.of(mz), true), new ScanListener() {
        }, () -> true);
        assertTrue(summary.cancelled());
        assertEquals(0, summary.filesScanned());
    }

    @Test
    void cancellationInTheMiddleKeepsAlreadyFoundFiles() throws IOException {
        AtomicLong seen = new AtomicLong();
        ScanSummary summary = scanner.scan(new ScanRequest(root, List.of(mz, elf), true), new ScanListener() {
            @Override
            public void onFileScanned(Path file, long count) {
                seen.set(count);
            }
        }, () -> seen.get() >= 1);
        assertTrue(summary.cancelled());
        assertEquals(1, summary.filesScanned());
    }

    @Test
    void singleFileCanBeScanned() throws IOException {
        List<ScanResult> found = new ArrayList<>();
        scanner.scan(new ScanRequest(root.resolve("program.exe"), List.of(mz), false), new ScanListener() {
            @Override
            public void onMatch(ScanResult result) {
                found.add(result);
            }
        }, () -> false);
        assertEquals(1, found.size());
        assertEquals(4, found.get(0).size());
    }

    @Test
    void missingPathIsRejected() {
        ScanRequest request = new ScanRequest(root.resolve("nope"), List.of(mz), true);
        assertThrows(InvalidScanRequestException.class, () -> scanner.scan(request, new ScanListener() {
        }, () -> false));
    }

    @Test
    void emptySignatureListIsRejected() {
        ScanRequest request = new ScanRequest(root, List.of(), true);
        assertThrows(InvalidScanRequestException.class, () -> scanner.scan(request, new ScanListener() {
        }, () -> false));
    }

    @Test
    void signatureWithOffsetIsFound() throws IOException {
        byte[] data = new byte[20];
        data[10] = (byte) 0xAB;
        data[11] = (byte) 0xCD;
        Files.write(root.resolve("offset.dat"), data);
        Signature withOffset = SignatureParser.create("Off", "10", "AB CD", "", "");
        assertEquals(List.of("offset.dat"), run(false, withOffset).stream().map(ScanResult::fileName).toList());
    }
}
