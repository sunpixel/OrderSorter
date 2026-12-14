package ru.teamnightmare.collection;

import org.junit.jupiter.api.Test;
import ru.teamnightmare.model.Order;

import java.util.Iterator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class CustomOrderListTest {
    @Test
    void expandsOwnArrayAndKeepsInsertionOrder() {
        CustomOrderList orders = new CustomOrderList();

        for (int index = 0; index < 12; index++) {
            orders.add(order(index));
        }

        assertEquals(12, orders.size());
        for (int index = 0; index < orders.size(); index++) {
            assertEquals(index, orders.get(index).orderId());
        }
    }

    @Test
    void setReturnsReplacedOrder() {
        CustomOrderList orders = new CustomOrderList();
        Order first = order(1);
        Order replacement = order(2);
        orders.add(first);

        Order previous = orders.set(0, replacement);

        assertSame(first, previous);
        assertSame(replacement, orders.get(0));
    }

    @Test
    void iteratesOverOrdersInTheirOrder() {
        CustomOrderList orders = new CustomOrderList();
        Order first = order(1);
        Order second = order(2);
        orders.add(first);
        orders.add(second);

        Iterator<Order> iterator = orders.iterator();

        assertSame(first, iterator.next());
        assertSame(second, iterator.next());
    }

    private Order order(long id) {
        return new Order(id, "N-" + id, "NEW", id, null, null, null);
    }
}
