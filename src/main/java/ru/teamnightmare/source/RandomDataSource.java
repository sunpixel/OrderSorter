package ru.teamnightmare.source;

import ru.teamnightmare.db.Database;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.validation.OrderValidator;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

/** Генерирует значения через Stream и сохраняет весь пакет RANDOM атомарно. */
public final class RandomDataSource implements DataSource {
    private final Database database;
    private final RandomGenerator random;

    public RandomDataSource(Database database) {
        this(database, new Random());
    }

    /** Фиксированный seed позволяет воспроизводить значения в тестах. */
    public RandomDataSource(Database database, RandomGenerator random) {
        this.database = Objects.requireNonNull(database, "Коннектор обязателен");
        this.random = Objects.requireNonNull(random, "Генератор случайных чисел обязателен");
    }

    /** Границы суммы включительны. База должна быть предварительно инициализирована. */
    public synchronized List<Order> generate(int count, long minimumKopecks, long maximumKopecks)
            throws SQLException {
        OrderValidator.validateCount(count);
        OrderValidator.validateRange(minimumKopecks, maximumKopecks);
        // Подготовка до транзакции: не держим блокировку БД во время генерации.
        List<GeneratedOrderData> values = IntStream.range(0, count)
                .mapToObj(index -> new GeneratedOrderData(
                        OrderValidator.STATUS_CODES.get(random.nextInt(OrderValidator.STATUS_CODES.size())),
                        nextAmount(minimumKopecks, maximumKopecks)))
                .toList();
        return database.createRandomBatch(values);
    }

    /** Диапазон по умолчанию для общего контракта: 0–100000 копеек. */
    @Override public List<Order> load(int count) throws SQLException {
        return generate(count, 0, 100_000);
    }

    private long nextAmount(long minimum, long maximum) {
        // Не вычисляем maximum + 1: при Long.MAX_VALUE это переполнение.
        long difference = maximum - minimum;
        if (difference == Long.MAX_VALUE) {
            return random.nextLong() & Long.MAX_VALUE;
        }
        return minimum + random.nextLong(difference + 1);
    }
}
