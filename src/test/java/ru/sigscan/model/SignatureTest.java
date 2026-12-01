package ru.sigscan.model;

import org.junit.jupiter.api.Test;
import ru.sigscan.exception.InvalidSignatureException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SignatureTest {

    private static Signature sig(int offset, byte[] bytes, boolean[] mask) {
        return new Signature("test", "", offset, bytes, mask, List.of());
    }

    @Test
    void matchesAtStartOfFile() {
        Signature s = sig(0, new byte[]{0x4D, 0x5A}, new boolean[]{true, true});
        assertTrue(s.matches(new byte[]{0x4D, 0x5A, 0x00}));
    }

    @Test
    void doesNotMatchDifferentBytes() {
        Signature s = sig(0, new byte[]{0x4D, 0x5A}, new boolean[]{true, true});
        assertFalse(s.matches(new byte[]{0x4D, 0x5B}));
    }

    @Test
    void wildcardByteMatchesAnything() {
        Signature s = sig(0, new byte[]{0x01, 0x00, 0x03}, new boolean[]{true, false, true});
        assertTrue(s.matches(new byte[]{0x01, (byte) 0xFF, 0x03}));
    }

    @Test
    void respectsOffset() {
        Signature s = sig(2, new byte[]{0x7F}, new boolean[]{true});
        assertTrue(s.matches(new byte[]{0, 0, 0x7F}));
        assertFalse(s.matches(new byte[]{0x7F, 0, 0}));
    }

    @Test
    void shortHeaderNeverMatches() {
        Signature s = sig(0, new byte[]{0x4D, 0x5A}, new boolean[]{true, true});
        assertFalse(s.matches(new byte[]{0x4D}));
        assertFalse(s.matches(new byte[0]));
    }

    @Test
    void hexPatternShowsWildcards() {
        Signature s = sig(0, new byte[]{0x4D, 0x00, 0x0A}, new boolean[]{true, false, true});
        assertEquals("4D ?? 0A", s.getHexPattern());
        assertEquals(3, s.requiredLength());
    }

    @Test
    void extensionsAreNormalized() {
        List<String> raw = List.of(".EXE", " dll ", "exe", "");
        Signature s = new Signature("x", "", 0, new byte[]{1}, new boolean[]{true}, raw);
        assertEquals(List.of("exe", "dll"), s.getExtensions());
    }

    @Test
    void rejectsEmptyName() {
        assertThrows(InvalidSignatureException.class,
                () -> new Signature("  ", "", 0, new byte[]{1}, new boolean[]{true}, List.of()));
    }

    @Test
    void rejectsNameWithSeparator() {
        assertThrows(InvalidSignatureException.class,
                () -> new Signature("a|b", "", 0, new byte[]{1}, new boolean[]{true}, List.of()));
    }

    @Test
    void rejectsNegativeAndHugeOffset() {
        assertThrows(InvalidSignatureException.class, () -> sig(-1, new byte[]{1}, new boolean[]{true}));
        assertThrows(InvalidSignatureException.class,
                () -> sig(Signature.MAX_OFFSET + 1, new byte[]{1}, new boolean[]{true}));
    }

    @Test
    void rejectsAllWildcardPattern() {
        assertThrows(InvalidSignatureException.class, () -> sig(0, new byte[]{0, 0}, new boolean[]{false, false}));
    }

    @Test
    void equalityIgnoresNameCase() {
        Signature a = new Signature("ELF", "", 0, new byte[]{1}, new boolean[]{true}, List.of());
        Signature b = new Signature("elf", "x", 5, new byte[]{2}, new boolean[]{true}, List.of());
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }
}
