package ru.teamnightmare.comparator;

import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Сравнивает заказы по сумме в копейках без вычитания значений. */
public final class OrderAmountKopecksComparator implements Comparator<Order> {
    @Override
    public int compare(Order first, Order second) {
        if (first == null || second == null) {
            throw new IllegalArgumentException("Для сравнения нужны два заказа.");
        }
        return Long.compare(first.amountKopecks(), second.amountKopecks());
    }
}
