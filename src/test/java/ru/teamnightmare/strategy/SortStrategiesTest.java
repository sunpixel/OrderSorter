package ru.teamnightmare.strategy;

import org.junit.jupiter.api.Test;
import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.comparator.OrderAmountKopecksComparator;
import ru.teamnightmare.comparator.OrderNumberComparator;
import ru.teamnightmare.comparator.OrderStatusComparator;
import ru.teamnightmare.model.Order;

import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class SortStrategiesTest {
    @Test
    void everyStrategySortsByEveryComparator() {
        SortStrategy[] strategies = {
                new BubbleSort(),
                new InsertionSort(),
                new SelectionSort(),
                new EvenOddSort()
        };

        assertAllStrategies(strategies, new OrderNumberComparator(), new long[]{3, 1, 2});
        assertAllStrategies(strategies, new OrderStatusComparator(), new long[]{1, 3, 2});
        assertAllStrategies(strategies, new OrderAmountKopecksComparator(), new long[]{3, 2, 1});
    }

    @Test
    void everyStrategyHandlesEmptyAndSingleElementLists() {
        SortStrategy[] strategies = {
                new BubbleSort(),
                new InsertionSort(),
                new SelectionSort(),
                new EvenOddSort(),
                new EvenValuesSort(new BubbleSort())
        };

        for (SortStrategy strategy : strategies) {
            CustomOrderList emptyOrders = new CustomOrderList();
            strategy.sort(emptyOrders, new OrderAmountKopecksComparator());
            assertEquals(0, emptyOrders.size());

            Order onlyOrder = order(1, "N-1", "NEW", Long.MAX_VALUE);
            CustomOrderList singleOrder = orders(onlyOrder);
            strategy.sort(singleOrder, new OrderAmountKopecksComparator());
            assertSame(onlyOrder, singleOrder.get(0));
        }
    }

    @Test
    void evenValuesSortKeepsOddOrdersAtTheirOriginalPositions() {
        SortStrategy[] delegates = {
                new BubbleSort(),
                new InsertionSort(),
                new SelectionSort(),
                new EvenOddSort()
        };

        for (SortStrategy delegate : delegates) {
            Order firstEven = order(1, "C", "NEW", 10);
            Order firstOdd = order(2, "A", "PAID", 7);
            Order secondEven = order(3, "B", "SHIPPED", 2);
            Order secondOdd = order(4, "D", "DONE", Long.MAX_VALUE);
            Order thirdEven = order(5, "E", "CANCELLED", 8);
            CustomOrderList actual = orders(firstEven, firstOdd, secondEven, secondOdd, thirdEven);

            new EvenValuesSort(delegate).sort(actual, new OrderAmountKopecksComparator());

            assertSame(secondEven, actual.get(0));
            assertSame(firstOdd, actual.get(1));
            assertSame(thirdEven, actual.get(2));
            assertSame(secondOdd, actual.get(3));
            assertSame(firstEven, actual.get(4));
        }
    }

    @Test
    void evenValuesSortRespectsSelectedField() {
        for (SortStrategy delegate : new SortStrategy[]{new BubbleSort(), new InsertionSort(), new SelectionSort(), new EvenOddSort()}) {
            Order first = order(1, "Z", "NEW", 2);
            Order odd = order(2, "M", "PAID", 3);
            Order last = order(3, "A", "DONE", 100);
            var byNumber = orders(first, odd, last);
            new EvenValuesSort(delegate).sort(byNumber, new OrderNumberComparator());
            assertSame(last, byNumber.get(0));
            assertSame(odd, byNumber.get(1));
            assertSame(first, byNumber.get(2));
            var byStatus = orders(last, odd, first);
            new EvenValuesSort(delegate).sort(byStatus, new OrderStatusComparator());
            assertSame(first, byStatus.get(0));
            assertSame(odd, byStatus.get(1));
            assertSame(last, byStatus.get(2));
        }
    }

    private void assertAllStrategies(
            SortStrategy[] strategies,
            Comparator<Order> comparator,
            long[] expectedIds
    ) {
        for (SortStrategy strategy : strategies) {
            CustomOrderList actual = unsortedOrders();

            strategy.sort(actual, comparator);

            for (int index = 0; index < expectedIds.length; index++) {
                assertEquals(expectedIds[index], actual.get(index).orderId());
            }
        }
    }

    private CustomOrderList unsortedOrders() {
        return orders(
                order(1, "N-20", "NEW", Long.MAX_VALUE),
                order(2, "N-3", "CANCELLED", 2),
                order(3, "N-100", "PAID", 0)
        );
    }

    private CustomOrderList orders(Order... values) {
        CustomOrderList result = new CustomOrderList();
        for (Order value : values) {
            result.add(value);
        }
        return result;
    }

    private Order order(long id, String number, String status, long amount) {
        return new Order(id, number, status, amount, null, null, null);
    }
}
