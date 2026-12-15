package ru.teamnightmare.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {
    @Test void parsesRublesExactly() {
        assertEquals(1000, Money.parseRubles("10"));
        assertEquals(1050, Money.parseRubles("10,50"));
        assertEquals(1050, Money.parseRubles("10.5"));
        assertEquals(1, Money.parseRubles("0,01"));
        assertEquals(0, Money.parseRubles("0"));
        assertEquals(Long.MAX_VALUE, Money.parseRubles("92233720368547758,07"));
    }
    @Test void rejectsRoundingOverflowAndInvalidSyntax() {
        for (String value : new String[]{"-1", "1,001", "1.234", "1e2", "NaN", "", " 10", "10 ", "1,2.3", "92233720368547758,08"}) {
            assertFalse(Money.isValidRubles(value), value);
            assertThrows(IllegalArgumentException.class, () -> Money.parseRubles(value), value);
        }
        assertFalse(Money.isValidRubles(null));
    }
    @Test void formatsDatabaseKopecksWithoutLoss() {
        assertEquals("0 руб. 00 коп.", Money.format(0));
        assertEquals("10 руб. 00 коп.", Money.format(1000));
        assertEquals("31 руб. 73 коп.", Money.format(3173));
        assertEquals("0 руб. 01 коп.", Money.format(1));
        assertEquals("92233720368547758 руб. 07 коп.", Money.format(Long.MAX_VALUE));
    }
}
