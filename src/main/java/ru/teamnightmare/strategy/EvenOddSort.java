package ru.teamnightmare.strategy;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Чётно-нечётная сортировка соседних заказов. */
public final class EvenOddSort implements SortStrategy {
    @Override
    public void sort(CustomOrderList orders, Comparator<Order> comparator) {
        requireArguments(orders, comparator);

        boolean swapped;
        do {
            swapped = swapOutOfOrderPairs(orders, comparator, 0);
            swapped |= swapOutOfOrderPairs(orders, comparator, 1);
        } while (swapped);
    }

    private boolean swapOutOfOrderPairs(
            CustomOrderList orders,
            Comparator<Order> comparator,
            int firstIndex
    ) {
        boolean swapped = false;
        for (int index = firstIndex; index + 1 < orders.size(); index += 2) {
            if (comparator.compare(orders.get(index), orders.get(index + 1)) > 0) {
                Order first = orders.get(index);
                orders.set(index, orders.get(index + 1));
                orders.set(index + 1, first);
                swapped = true;
            }
        }
        return swapped;
    }

    private void requireArguments(CustomOrderList orders, Comparator<Order> comparator) {
        if (orders == null || comparator == null) {
            throw new IllegalArgumentException("Список заказов и компаратор обязательны.");
        }
    }
}
