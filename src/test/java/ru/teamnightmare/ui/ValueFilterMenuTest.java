package ru.teamnightmare.ui;

import org.junit.jupiter.api.Test;
import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;

class ValueFilterMenuTest {
    private CustomOrderList orders() {
        var orders = new CustomOrderList();
        orders.add(new Order(1, "AUTO-001", "NEW", 10000, null, null, null));
        orders.add(new Order(2, "AUTO-002", "PAID", 20050, null, null, null));
        orders.add(new Order(3, "AUTO-003", "DONE", 30000, null, null, null));
        return orders;
    }
    private CustomOrderList select(String commands, CustomOrderList original) throws IOException {
        var output = new PrintWriter(new StringWriter());
        var input = new ConsoleInput(new BufferedReader(new StringReader(commands)), output);
        return new ValueFilterMenu(input, output).apply(original);
    }
    @Test void amountConditionsIncludeBoundaries() throws IOException {
        assertEquals(1, select("2\n3\n200,50\n", orders()).size());
        assertEquals(2, select("3\n3\n200.50\n", orders()).size());
        assertEquals(2, select("4\n3\n200,50\n", orders()).size());
        assertEquals(2, select("5\n3\n200,50\n300\n", orders()).size());
        assertEquals(1, select("5\n3\n200,50\n200,50\n", orders()).size());
        assertEquals(0, select("3\n3\n1000\n", orders()).size());
    }
    @Test void retriesInvalidMoneyAndReversedRange() throws IOException {
        var actual = select("5\n3\nabc\n-1\n200,50\n100\n300\n", orders());
        assertEquals(2, actual.size());
        assertEquals(2, actual.get(0).orderId());
    }
    @Test void statusUsesBusinessOrderAndValidatesInput() throws IOException {
        assertEquals(2, select("2\n2\nBAD\nPAID\n", orders()).get(0).orderId());
        assertEquals(2, select("3\n2\nPAID\n", orders()).size());
        assertEquals(2, select("4\n2\nPAID\n", orders()).size());
        assertEquals(2, select("5\n2\nPAID\nNEW\nDONE\n", orders()).size());
    }
    @Test void numbersAllowAutomaticPrefixAndExactMatch() throws IOException {
        assertEquals(2, select("2\n1\nAUTO-002\n", orders()).get(0).orderId());
        assertEquals(2, select("3\n1\nAUTO-002\n", orders()).size());
        assertEquals(2, select("4\n1\nAUTO-002\n", orders()).size());
        assertEquals(2, select("5\n1\nAUTO-002\nAUTO-001\nAUTO-003\n", orders()).size());
    }
    @Test void doesNotModifyOriginalAndHandlesNoCondition() throws IOException {
        var original = orders();
        assertSame(original, select("1\n", original));
        select("2\n3\n200,50\n", original);
        assertEquals(3, original.size());
        assertEquals(1, original.get(0).orderId());
    }
    @Test void eofAbortsCondition() {
        assertThrows(EOFException.class, () -> select("5\n3\n100\n", orders()));
    }
}
