package ru.teamnightmare.comparator;

import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Сравнивает статусы в установленном бизнес-порядке. */
public final class OrderStatusComparator implements Comparator<Order> {
    @Override
    public int compare(Order first, Order second) {
        return Integer.compare(statusRank(first), statusRank(second));
    }

    private int statusRank(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Для сравнения нужен заказ.");
        }

        return switch (order.statusCode()) {
            case "NEW" -> 0;
            case "PAID" -> 1;
            case "SHIPPED" -> 2;
            case "DONE" -> 3;
            case "CANCELLED" -> 4;
            default -> throw new IllegalArgumentException(
                    "Неизвестный статус заказа: " + order.statusCode()
            );
        };
    }
}
