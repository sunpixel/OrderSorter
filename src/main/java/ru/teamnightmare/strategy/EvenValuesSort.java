package ru.teamnightmare.strategy;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.comparator.OrderAmountKopecksComparator;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

/**
 * Сортирует только заказы с чётной суммой по возрастанию суммы, не меняя места нечётных.
 * Переданный компаратор не выбирает поле: этот специальный режим всегда работает с суммой.
 */
// ПРЕДЛОЖЕНИЕ: при расширении API выделить отдельный контракт числового режима,
// чтобы параметр Comparator не создавал ожидания выбора произвольного поля.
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
        if (orders == null) {
            throw new IllegalArgumentException("Список заказов обязателен.");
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

        strategy.sort(evenOrders, new OrderAmountKopecksComparator());
        for (int index = 0; index < evenCount; index++) {
            orders.set(evenPositions[index], evenOrders.get(index));
        }
    }
}
