package ru.sigscan.service;

import org.junit.jupiter.api.Test;
import ru.sigscan.exception.InvalidSignatureException;
import ru.sigscan.model.Signature;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SignatureParserTest {

    @Test
    void parsesSpacedHex() {
        SignatureParser.BytePattern p = SignatureParser.parseHex("4D 5A");
        assertArrayEquals(new byte[]{0x4D, 0x5A}, p.bytes());
        assertArrayEquals(new boolean[]{true, true}, p.mask());
    }

    @Test
    void parsesCompactLowerCaseHex() {
        assertArrayEquals(new byte[]{0x7F, 0x45, 0x4C, 0x46}, SignatureParser.parseHex("7f454c46").bytes());
    }

    @Test
    void parsesPrefixAndCommas() {
        assertArrayEquals(new byte[]{0x4D, 0x5A}, SignatureParser.parseHex("0x4D, 0x5A").bytes());
    }

    @Test
    void parsesWildcards() {
        SignatureParser.BytePattern p = SignatureParser.parseHex("CA ?? BA");
        assertArrayEquals(new boolean[]{true, false, true}, p.mask());
    }

    @Test
    void rejectsOddLength() {
        assertThrows(InvalidSignatureException.class, () -> SignatureParser.parseHex("4D5"));
    }

    @Test
    void rejectsNonHexCharacters() {
        assertThrows(InvalidSignatureException.class, () -> SignatureParser.parseHex("4G 5A"));
    }

    @Test
    void rejectsEmptyAndNull() {
        assertThrows(InvalidSignatureException.class, () -> SignatureParser.parseHex("   "));
        assertThrows(InvalidSignatureException.class, () -> SignatureParser.parseHex(null));
    }

    @Test
    void parsesOffsetInDecimalAndHex() {
        assertEquals(60, SignatureParser.parseOffset("60"));
        assertEquals(60, SignatureParser.parseOffset("0x3C"));
        assertEquals(0, SignatureParser.parseOffset(""));
    }

    @Test
    void rejectsBadOffset() {
        assertThrows(InvalidSignatureException.class, () -> SignatureParser.parseOffset("abc"));
    }

    @Test
    void parsesExtensionsWithDifferentSeparators() {
        assertEquals(List.of("exe", "dll", "sys"), SignatureParser.parseExtensions(".exe, DLL; sys"));
        assertTrue(SignatureParser.parseExtensions(" ").isEmpty());
    }

    @Test
    void lineRoundTrip() {
        Signature original = SignatureParser.create("My type", "4", "AA ?? BB", "xyz,abc", "Описание");
        Signature restored = SignatureParser.parseLine(SignatureParser.formatLine(original));
        assertEquals(original.getName(), restored.getName());
        assertEquals(original.getOffset(), restored.getOffset());
        assertEquals(original.getHexPattern(), restored.getHexPattern());
        assertEquals(original.getExtensions(), restored.getExtensions());
        assertEquals(original.getDescription(), restored.getDescription());
    }

    @Test
    void rejectsLineWithWrongFieldCount() {
        assertThrows(InvalidSignatureException.class, () -> SignatureParser.parseLine("name|0|4D 5A"));
    }
}
