package ru.teamnightmare.comparator;

import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Сравнивает заказы по номеру в лексикографическом порядке. */
public final class OrderNumberComparator implements Comparator<Order> {
    @Override
    public int compare(Order first, Order second) {
        requireOrders(first, second);
        return first.orderNumber().compareTo(second.orderNumber());
    }

    private void requireOrders(Order first, Order second) {
        if (first == null || second == null) {
            throw new IllegalArgumentException("Для сравнения нужны два заказа.");
        }
    }
}
