package ru.teamnightmare.analysis;

import ru.teamnightmare.model.Order;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Многопоточный подсчёт повторений заказов по выбранным полям. */
public final class OccurrenceCounter {

    private OccurrenceCounter() {
    }

    /** Поля, которые пользователь может выбрать как критерии совпадения. */
    public enum Field {
        ORDER_NUMBER,
        STATUS_CODE,
        AMOUNT_KOPECKS
    }

    /** Ключ группы. Не выбранные поля имеют значение null. */
    public record OccurrenceKey(String orderNumber, String statusCode, Long amountKopecks) {
    }

    /** Использует доступное число процессоров (но не менее одного потока). */
    public static Map<OccurrenceKey, Long> count(
            Iterable<Order> orders,
            Set<Field> selectedFields) {

        return count(orders, selectedFields,
                Runtime.getRuntime().availableProcessors());
    }

    /**
     * Замечание: Collection<Order> не принимает CustomOrderList из меню.
     * Исправление: принимаем Iterable<Order> и копируем элементы перед запуском задач.
     * Используем существующую модель ru.teamnightmare.model.Order, а не db.Order.
     * Проверяем null до запуска потоков, чтобы ошибка входа не скрывалась в ExecutionException.
     * Разбивает коллекцию на части и считает каждую часть отдельной задачей.
     * Возвращает количество всех групп, включая те, которые встретились один раз.
     */
    public static Map<OccurrenceKey, Long> count(
            Iterable<Order> orders,
            Set<Field> selectedFields,
            int threadCount) {

        Objects.requireNonNull(orders, "Коллекция заказов не должна быть null");
        Objects.requireNonNull(selectedFields, "Набор полей не должен быть null");

        if (selectedFields.isEmpty()) {
            throw new IllegalArgumentException(
                    "Нужно выбрать хотя бы одно поле для подсчёта");
        }

        if (threadCount < 1) {
            throw new IllegalArgumentException(
                    "Количество потоков должно быть больше нуля");
        }

        Set<Field> fields = EnumSet.copyOf(selectedFields);
        List<Order> snapshot = new ArrayList<>();
        for (Order order : orders) {
            snapshot.add(Objects.requireNonNull(order, "Заказ не должен быть null"));
        }

        if (snapshot.isEmpty()) {
            return Map.of();
        }

        int workers = Math.min(threadCount, snapshot.size());
        int chunkSize = (snapshot.size() + workers - 1) / workers;

        try (ExecutorService executor = Executors.newFixedThreadPool(workers)) {

            List<Future<Map<OccurrenceKey, Long>>> tasks = new ArrayList<>();

            for (int start = 0; start < snapshot.size(); start += chunkSize) {
                int from = start;
                int to = Math.min(start + chunkSize, snapshot.size());

                tasks.add(executor.submit(
                        () -> countPart(snapshot.subList(from, to), fields)));
            }

            Map<OccurrenceKey, Long> result = new HashMap<>();

            for (Future<Map<OccurrenceKey, Long>> task : tasks) {
                for (Map.Entry<OccurrenceKey, Long> entry : task.get().entrySet()) {
                    result.merge(entry.getKey(), entry.getValue(), Long::sum);
                }
            }

            return Map.copyOf(result);

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Подсчёт повторений был прерван", exception);

        } catch (ExecutionException exception) {
            throw new IllegalStateException(
                    "Не удалось выполнить подсчёт повторений",
                    exception.getCause());
        }
    }

    /** Возвращает только группы, которые встретились более одного раза. */
    public static Map<OccurrenceKey, Long> countDuplicates(
            Iterable<Order> orders,
            Set<Field> selectedFields,
            int threadCount) {

        Map<OccurrenceKey, Long> all =
                count(orders, selectedFields, threadCount);

        Map<OccurrenceKey, Long> duplicates = new HashMap<>();

        all.forEach((key, amount) -> {
            if (amount > 1) {
                duplicates.put(key, amount);
            }
        });

        return Map.copyOf(duplicates);
    }

    private static Map<OccurrenceKey, Long> countPart(
            List<Order> orders,
            Set<Field> fields) {

        Map<OccurrenceKey, Long> counts = new HashMap<>();

        for (Order order : orders) {
            OccurrenceKey key = new OccurrenceKey(
                    fields.contains(Field.ORDER_NUMBER) ? order.orderNumber() : null,
                    fields.contains(Field.STATUS_CODE) ? order.statusCode() : null,
                    fields.contains(Field.AMOUNT_KOPECKS) ? order.amountKopecks() : null
            );

            counts.merge(key, 1L, Long::sum);
        }

        return counts;
    }
}
