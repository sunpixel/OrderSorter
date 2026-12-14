package ru.teamnightmare.strategy;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Сортировка заказов вставками. */
public final class InsertionSort implements SortStrategy {
    @Override
    public void sort(CustomOrderList orders, Comparator<Order> comparator) {
        requireArguments(orders, comparator);

        for (int index = 1; index < orders.size(); index++) {
            Order current = orders.get(index);
            int insertionIndex = index - 1;

            while (insertionIndex >= 0
                    && comparator.compare(orders.get(insertionIndex), current) > 0) {
                orders.set(insertionIndex + 1, orders.get(insertionIndex));
                insertionIndex--;
            }
            orders.set(insertionIndex + 1, current);
        }
    }

    private void requireArguments(CustomOrderList orders, Comparator<Order> comparator) {
        if (orders == null || comparator == null) {
            throw new IllegalArgumentException("Список заказов и компаратор обязательны.");
        }
    }
}
