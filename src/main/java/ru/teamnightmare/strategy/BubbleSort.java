package ru.teamnightmare.strategy;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Пузырьковая сортировка соседних заказов. */
public final class BubbleSort implements SortStrategy {
    @Override
    public void sort(CustomOrderList orders, Comparator<Order> comparator) {
        requireArguments(orders, comparator);

        for (int unsortedEnd = orders.size() - 1; unsortedEnd > 0; unsortedEnd--) {
            boolean swapped = false;
            for (int index = 0; index < unsortedEnd; index++) {
                if (comparator.compare(orders.get(index), orders.get(index + 1)) > 0) {
                    swap(orders, index, index + 1);
                    swapped = true;
                }
            }
            if (!swapped) {
                return;
            }
        }
    }

    private void swap(CustomOrderList orders, int firstIndex, int secondIndex) {
        Order first = orders.get(firstIndex);
        orders.set(firstIndex, orders.get(secondIndex));
        orders.set(secondIndex, first);
    }

    private void requireArguments(CustomOrderList orders, Comparator<Order> comparator) {
        if (orders == null || comparator == null) {
            throw new IllegalArgumentException("Список заказов и компаратор обязательны.");
        }
    }
}
