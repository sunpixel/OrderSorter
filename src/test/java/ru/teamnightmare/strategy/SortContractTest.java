package ru.teamnightmare.strategy;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.comparator.*;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.validation.OrderValidator;

import java.util.*;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.*;

/** Проверка результата по эталону JDK без требования стабильности для равных ключей. */
class SortContractTest {
    @TestFactory Stream<DynamicTest> algorithmsMatchReferenceAndPreserveRecords() {
        return IntStream.range(0, 4).boxed().flatMap(algorithm ->
                IntStream.range(0, 3).boxed().flatMap(field ->
                        IntStream.range(0, 2).boxed().flatMap(direction ->
                                IntStream.rangeClosed(1, 3).mapToObj(mode -> DynamicTest.dynamicTest(
                                        "algorithm=" + algorithm + ",field=" + field + ",direction=" + direction + ",mode=" + mode,
                                        () -> check(algorithm, field, direction, mode))))));
    }

    private void check(int algorithm, int field, int direction, int mode) {
        Comparator<Order> comparator = switch (field) {
            case 0 -> new OrderNumberComparator();
            case 1 -> new OrderStatusComparator();
            default -> new OrderAmountKopecksComparator();
        };
        if (direction == 1) comparator = comparator.reversed();
        for (int seed = 0; seed < 10; seed++) {
            Random random = new Random(seed);
            List<Order> original = IntStream.range(0, 64).mapToObj(i -> new Order(
                    i + 1, "N-" + random.nextInt(8),
                    OrderValidator.STATUS_CODES.get(random.nextInt(5)),
                    i == 0 ? Long.MAX_VALUE : random.nextInt(100), null, null, null)).toList();
            List<Order> input = mode == 3 ? original.stream().filter(o -> o.amountKopecks() % 2 == 0).toList() : original;
            var actual = new CustomOrderList();
            input.forEach(actual::add);
            SortStrategy strategy = switch (algorithm) {
                case 0 -> new BubbleSort();
                case 1 -> new InsertionSort();
                case 2 -> new SelectionSort();
                default -> new EvenOddSort();
            };
            if (mode == 2) strategy = new EvenValuesSort(strategy);
            strategy.sort(actual, comparator);
            var result = StreamSupport.stream(actual.spliterator(), false).toList();
            assertEquals(input.size(), result.size());
            assertEquals(new HashSet<>(input), new HashSet<>(result), "Lost or changed records");
            var expected = new ArrayList<>(mode == 2
                    ? input.stream().filter(o -> o.amountKopecks() % 2 == 0).toList() : input);
            expected.sort(comparator);
            var compared = mode == 2 ? result.stream().filter(o -> o.amountKopecks() % 2 == 0).toList() : result;
            assertEquals(expected.size(), compared.size());
            for (int i = 0; i < expected.size(); i++) {
                assertEquals(0, comparator.compare(expected.get(i), compared.get(i)), "Incorrect order at " + i);
            }
            if (mode == 2) {
                for (int i = 0; i < input.size(); i++) {
                    if (input.get(i).amountKopecks() % 2 != 0) assertSame(input.get(i), result.get(i));
                }
            }
        }
    }
}
