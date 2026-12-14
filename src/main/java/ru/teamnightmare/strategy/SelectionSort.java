package ru.teamnightmare.strategy;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Сортировка заказов выбором минимального элемента. */
public final class SelectionSort implements SortStrategy {
    @Override
    public void sort(CustomOrderList orders, Comparator<Order> comparator) {
        requireArguments(orders, comparator);

        for (int currentIndex = 0; currentIndex < orders.size() - 1; currentIndex++) {
            int minimumIndex = currentIndex;
            for (int candidateIndex = currentIndex + 1;
                 candidateIndex < orders.size();
                 candidateIndex++) {
                if (comparator.compare(orders.get(candidateIndex), orders.get(minimumIndex)) < 0) {
                    minimumIndex = candidateIndex;
                }
            }
            if (minimumIndex != currentIndex) {
                swap(orders, currentIndex, minimumIndex);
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
