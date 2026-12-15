package ru.teamnightmare.strategy;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Сортирует чётные суммы по выбранному компаратору, сохраняя позиции нечётных. */
public final class EvenValuesSort implements SortStrategy {
    private final SortStrategy strategy;

    public EvenValuesSort(SortStrategy strategy) {
        if (strategy == null) {
            throw new IllegalArgumentException("Стратегия сортировки обязательна.");
        }
        this.strategy = strategy;
    }

    @Override
    public void sort(CustomOrderList orders, Comparator<Order> comparator) {
        if (orders == null || comparator == null) {
            throw new IllegalArgumentException("Список заказов и компаратор обязательны.");
        }

        CustomOrderList evenOrders = new CustomOrderList();
        int[] evenPositions = new int[orders.size()];
        int evenCount = 0;

        for (int index = 0; index < orders.size(); index++) {
            Order order = orders.get(index);
            if (order.amountKopecks() % 2 == 0) {
                evenOrders.add(order);
                evenPositions[evenCount++] = index;
            }
        }

        strategy.sort(evenOrders, comparator);
        for (int index = 0; index < evenCount; index++) {
            orders.set(evenPositions[index], evenOrders.get(index));
        }
    }
}
