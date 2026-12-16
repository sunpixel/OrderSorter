package ru.teamnightmare.analysis;

import org.junit.jupiter.api.Test;
import ru.teamnightmare.model.Order;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OccurrenceCounterTest {
    private static final OffsetDateTime DATE = OffsetDateTime.parse("2026-12-01T10:00:00Z");

    @Test
    void shouldCountByOneSelectedField() {
        List<Order> orders = List.of(
                order(1, "A-1", "NEW", 100),
                order(2, "A-1", "PAID", 200),
                order(3, "B-1", "NEW", 100));

        Map<OccurrenceCounter.OccurrenceKey, Long> result = OccurrenceCounter.count(
                orders, Set.of(OccurrenceCounter.Field.ORDER_NUMBER), 2);

        assertEquals(2L, result.get(new OccurrenceCounter.OccurrenceKey("A-1", null, null)));
        assertEquals(1L, result.get(new OccurrenceCounter.OccurrenceKey("B-1", null, null)));
    }

    @Test
    void shouldRequireAllSelectedFieldsToMatch() {
        List<Order> orders = List.of(
                order(1, "A-1", "NEW", 100),
                order(2, "A-1", "NEW", 100),
                order(3, "A-1", "PAID", 100));

        Map<OccurrenceCounter.OccurrenceKey, Long> result = OccurrenceCounter.count(
                orders, Set.of(OccurrenceCounter.Field.ORDER_NUMBER,
                        OccurrenceCounter.Field.STATUS_CODE), 3);

        assertEquals(2L, result.get(new OccurrenceCounter.OccurrenceKey("A-1", "NEW", null)));
        assertEquals(1L, result.get(new OccurrenceCounter.OccurrenceKey("A-1", "PAID", null)));
    }

    @Test
    void shouldReturnOnlyDuplicateGroupsWhenRequested() {
        List<Order> orders = List.of(
                order(1, "A-1", "NEW", 100),
                order(2, "A-1", "NEW", 100),
                order(3, "B-1", "PAID", 200));

        Map<OccurrenceCounter.OccurrenceKey, Long> result = OccurrenceCounter.countDuplicates(
                orders, Set.of(OccurrenceCounter.Field.STATUS_CODE), 2);

        assertEquals(Map.of(new OccurrenceCounter.OccurrenceKey(null, "NEW", null), 2L), result);
    }

    @Test
    void shouldRejectEmptySelectionAndInvalidThreadCount() {
        assertThrows(IllegalArgumentException.class,
                () -> OccurrenceCounter.count(List.of(), Set.of(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> OccurrenceCounter.count(List.of(order(1, "A", "NEW", 1)),
                        Set.of(OccurrenceCounter.Field.ORDER_NUMBER), 0));
    }

    @Test
    void shouldAcceptCustomOrderListWithoutChangingItsOrder() {
        var orders = new ru.teamnightmare.collection.CustomOrderList();
        Order first = order(1, "A", "NEW", 100);
        Order second = order(2, "B", "NEW", 100);
        orders.add(first);
        orders.add(second);

        assertEquals(Map.of(new OccurrenceCounter.OccurrenceKey(null, "NEW", null), 2L),
                OccurrenceCounter.count(orders, Set.of(OccurrenceCounter.Field.STATUS_CODE)));
        assertEquals(first, orders.get(0));
        assertEquals(second, orders.get(1));
        assertEquals(2, orders.size());
    }

    @Test
    void shouldCountAmountsAndMergeUnevenChunks() {
        List<Order> orders = java.util.stream.IntStream.range(0, 101)
                .mapToObj(i -> order(i, "A", "NEW", i % 2)).toList();
        Set<OccurrenceCounter.Field> fields = Set.of(OccurrenceCounter.Field.AMOUNT_KOPECKS);
        var expected = Map.of(
                new OccurrenceCounter.OccurrenceKey(null, null, 0L), 51L,
                new OccurrenceCounter.OccurrenceKey(null, null, 1L), 50L);

        assertEquals(expected, OccurrenceCounter.count(orders, fields, 1));
        assertEquals(expected, OccurrenceCounter.count(orders, fields, 4));
        assertEquals(expected, OccurrenceCounter.count(orders, fields, 200));
    }

    @Test
    void shouldHandleEmptyInputAndReturnImmutableResults() {
        var fields = Set.of(OccurrenceCounter.Field.ORDER_NUMBER);
        assertEquals(Map.of(), OccurrenceCounter.count(List.of(), fields, 2));
        var result = OccurrenceCounter.count(List.of(order(1, "A", "NEW", 1)), fields, 2);
        assertThrows(UnsupportedOperationException.class, result::clear);
        assertEquals(Map.of(), OccurrenceCounter.countDuplicates(
                List.of(order(1, "A", "NEW", 1)), fields, 2));
    }

    @Test
    void shouldRejectNullInputsAndElementsBeforeStartingWorkers() {
        var fields = Set.of(OccurrenceCounter.Field.ORDER_NUMBER);
        assertThrows(NullPointerException.class, () -> OccurrenceCounter.count(null, fields, 1));
        assertThrows(NullPointerException.class, () -> OccurrenceCounter.count(List.of(), null, 1));
        assertThrows(NullPointerException.class, () -> OccurrenceCounter.count(
                java.util.Arrays.asList(order(1, "A", "NEW", 1), null), fields, 2));
    }

    private static Order order(long id, String number, String status, long amount) {
        return new Order(id, number, status, amount, null, DATE, DATE);
    }
}
