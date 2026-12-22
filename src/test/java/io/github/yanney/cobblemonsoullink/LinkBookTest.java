package io.github.yanney.cobblemonsoullink;

import io.github.yanney.cobblemonsoullink.link.LinkBook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LinkBookTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), x = UUID.randomUUID(), y = UUID.randomUUID();
    private LinkBook book;

    @BeforeEach
    void start() {
        book = new LinkBook();
        book.start(UUID.randomUUID(), UUID.randomUUID());
    }

    @Test
    void sameZoneMakesAPair() {
        assertFalse(book.capture(0, a, "Onix", "plains").complete());
        assertTrue(book.zoneUsed(0, "plains"));
        assertFalse(book.zoneUsed(1, "plains"));
        assertTrue(book.capture(1, b, "Rattata", "plains").complete());
        assertSame(book.pairOf(a), book.pairOf(b));
    }

    @Test
    void differentZonesStayApart() {
        book.capture(0, a, "Onix", "plains");
        book.capture(1, b, "Rattata", "forest");
        assertEquals(2, book.pairs().size());
        book.faint(a);
        assertEquals(List.of(a), book.condemned());
    }

    @Test
    void faintCondemnsBothOnlyOnce() {
        book.capture(0, a, "Onix", "plains");
        book.capture(1, b, "Rattata", "plains");
        book.capture(0, x, "Abo", "forest");
        assertEquals(1, book.faint(b).fallen());
        assertNull(book.faint(a), "l'âme sœur ne doit pas compter comme un deuxième K.O.");
        assertEquals(List.of(a, b), book.condemned());
        assertNull(book.faint(y), "un Pokémon inconnu ne compte pas");
    }

    @Test
    void lateCaptureJoinsItsDeadPartner() {
        book.capture(0, a, "Onix", "plains");
        book.faint(a);
        book.buried(a);
        assertTrue(book.capture(1, b, "Rattata", "plains").dead());
        assertEquals(List.of(b), book.condemned());
    }

    @Test
    void saveAndLoadKeepEverything() {
        book.capture(0, a, "Onix", "plains");
        book.capture(1, b, "Rattata", "plains");
        book.capture(1, y, "Abo", "forest");
        book.faint(a);
        book.setBadges(3);
        LinkBook copy = LinkBook.load(book.save());
        assertEquals(book.save(), copy.save());
        assertEquals(List.of(a, b), copy.condemned());
        assertEquals(3, copy.badges());
        assertFalse(LinkBook.load(new LinkBook().save()).started());
    }
}
