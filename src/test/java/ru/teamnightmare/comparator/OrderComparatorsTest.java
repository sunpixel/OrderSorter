package ru.teamnightmare.comparator;

import org.junit.jupiter.api.Test;
import ru.teamnightmare.model.Order;

import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderComparatorsTest {
    @Test
    void comparesOrderNumbersLexicographically() {
        OrderNumberComparator comparator = new OrderNumberComparator();

        assertTrue(comparator.compare(order("A-10", "NEW", 0), order("A-2", "NEW", 0)) < 0);
    }

    @Test
    void comparesStatusesInBusinessOrder() {
        OrderStatusComparator comparator = new OrderStatusComparator();

        assertTrue(comparator.compare(order("1", "NEW", 0), order("2", "PAID", 0)) < 0);
        assertTrue(comparator.compare(order("2", "PAID", 0), order("3", "SHIPPED", 0)) < 0);
        assertTrue(comparator.compare(order("3", "SHIPPED", 0), order("4", "DONE", 0)) < 0);
        assertTrue(comparator.compare(order("4", "DONE", 0), order("5", "CANCELLED", 0)) < 0);
    }

    @Test
    void comparesLongMaximumValueWithoutOverflow() {
        OrderAmountKopecksComparator comparator = new OrderAmountKopecksComparator();

        assertTrue(comparator.compare(order("maximum", "NEW", Long.MAX_VALUE), order("zero", "NEW", 0)) > 0);
    }

    private Order order(String number, String status, long amount) {
        return new Order(0, number, status, amount, null, null, null);
    }
}
