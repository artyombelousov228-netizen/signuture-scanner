package ru.sigscan.model;

import org.junit.jupiter.api.Test;
import ru.sigscan.service.SignatureParser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ScanRequestTest {

    private final Signature mz = SignatureParser.create("MZ", "0", "4D 5A", "exe", "");
    private final Signature withOffset = SignatureParser.create("Off", "10", "AA BB CC", "", "");

    @Test
    void headerSizeIsMaximumOfRequiredLengths() {
        ScanRequest request = new ScanRequest(Path.of("."), List.of(mz, withOffset), true);
        assertEquals(13, request.maxHeaderSize());
    }

    @Test
    void headerSizeOfEmptyListIsZero() {
        assertEquals(0, new ScanRequest(Path.of("."), List.of(), true).maxHeaderSize());
    }

    @Test
    void depthDependsOnRecursiveFlag() {
        assertEquals(Integer.MAX_VALUE, new ScanRequest(Path.of("."), List.of(mz), true).maxDepth());
        assertEquals(1, new ScanRequest(Path.of("."), List.of(mz), false).maxDepth());
    }

    @Test
    void signatureListIsDefensivelyCopied() {
        List<Signature> source = new ArrayList<>(List.of(mz));
        ScanRequest request = new ScanRequest(Path.of("."), source, true);
        source.add(withOffset);
        assertEquals(1, request.signatures().size());
        assertThrows(UnsupportedOperationException.class, () -> request.signatures().add(withOffset));
    }
}
