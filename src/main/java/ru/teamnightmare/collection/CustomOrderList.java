package ru.teamnightmare.collection;

import ru.teamnightmare.model.Order;

import java.util.Iterator;
import java.util.NoSuchElementException;

/** Изменяемый список заказов на основе собственного массива. */
public final class CustomOrderList implements Iterable<Order> {
    private static final int INITIAL_CAPACITY = 10;

    private Order[] elements;
    private int size;

    public CustomOrderList() {
        elements = new Order[INITIAL_CAPACITY];
    }

    public void add(Order order) {
        requireOrder(order);
        ensureCapacity(size + 1);
        elements[size++] = order;
    }

    public Order get(int index) {
        checkIndex(index);
        return elements[index];
    }

    public Order set(int index, Order order) {
        checkIndex(index);
        requireOrder(order);
        Order previous = elements[index];
        elements[index] = order;
        return previous;
    }

    public int size() {
        return size;
    }

    @Override
    public Iterator<Order> iterator() {
        return new Iterator<>() {
            private int currentIndex;

            @Override
            public boolean hasNext() {
                return currentIndex < size;
            }

            @Override
            public Order next() {
                if (!hasNext()) {
                    throw new NoSuchElementException("В списке больше нет заказов.");
                }
                return elements[currentIndex++];
            }
        };
    }

    private void ensureCapacity(int requiredCapacity) {
        if (requiredCapacity <= elements.length) {
            return;
        }

        int newCapacity = elements.length * 2;
        if (newCapacity < requiredCapacity) {
            newCapacity = requiredCapacity;
        }

        Order[] expanded = new Order[newCapacity];
        for (int index = 0; index < size; index++) {
            expanded[index] = elements[index];
        }
        elements = expanded;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException(
                    "Индекс " + index + " вне диапазона от 0 до " + (size - 1) + "."
            );
        }
    }

    private void requireOrder(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Заказ не должен быть null.");
        }
    }
}
