package ru.teamnightmare.strategy;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

/** Контракт сортировки изменяемого списка заказов. */
public interface SortStrategy {
    void sort(CustomOrderList orders, Comparator<Order> comparator);
}
