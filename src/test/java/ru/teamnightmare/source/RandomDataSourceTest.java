package ru.teamnightmare.source;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.teamnightmare.db.Database;
import ru.teamnightmare.model.Order;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class RandomDataSourceTest {
    @TempDir
    Path directory;
    private Database database;

    @BeforeEach
    void initialize() throws Exception {
        database = Database.at(directory.resolve("random.db"));
        database.initialize();
    }

    @Test
    void persistsBatchAndReturnsFinalRows() throws Exception {
        List<Order> orders = new RandomDataSource(database, new Random(42)).generate(50, 10, 20);
        assertEquals(50, orders.size());
        Long batchId = orders.getFirst().batchId();
        assertNotNull(batchId);
        for (Order order : orders) {
            assertTrue(order.orderNumber().matches("AUTO-[0-9]{12,19}"));
            assertEquals(batchId, order.batchId());
            assertTrue(order.amountKopecks() >= 10 && order.amountKopecks() <= 20);
            assertEquals(order, database.findOrder(order.orderId()).orElseThrow());
        }
        assertEquals(50, scalar("SELECT requested_count FROM import_batch"));
        assertEquals(50, scalar("SELECT loaded_count FROM import_batch WHERE source_code = 'RANDOM'"));
    }

    @Test
    void validatesArgumentsBeforeWriting() throws Exception {
        RandomDataSource source = new RandomDataSource(database);
        assertThrows(IllegalArgumentException.class, () -> source.generate(0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> source.generate(10001, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> source.generate(1, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> source.generate(1, 2, 1));
        assertEquals(0, scalar("SELECT count(*) FROM import_batch"));
        assertEquals(0, scalar("SELECT last_value FROM order_number_sequence"));
    }

    @Test
    void supportsInclusiveLongBoundsAndRepeatableValues() throws Exception {
        assertEquals(0, new RandomDataSource(database).generate(1, 0, 0).getFirst().amountKopecks());
        assertEquals(Long.MAX_VALUE, new RandomDataSource(database)
                .generate(1, Long.MAX_VALUE, Long.MAX_VALUE).getFirst().amountKopecks());
        List<Order> first = new RandomDataSource(database, new Random(42)).generate(30, 0, Long.MAX_VALUE);
        List<Order> second = new RandomDataSource(database, new Random(42)).generate(30, 0, Long.MAX_VALUE);
        for (int i = 0; i < first.size(); i++) {
            assertEquals(first.get(i).amountKopecks(), second.get(i).amountKopecks());
            assertEquals(first.get(i).statusCode(), second.get(i).statusCode());
            assertNotEquals(first.get(i).orderNumber(), second.get(i).orderNumber());
        }
    }

    @Test
    void rollsBackWholeBatchWhenFillingFails() throws Exception {
        execute("CREATE TRIGGER reject_generated_amount BEFORE UPDATE OF amount_kopecks ON orders " +
                "WHEN NEW.amount_kopecks = 777 BEGIN SELECT RAISE(ABORT, 'Ошибка заполнения'); END");
        assertThrows(SQLException.class, () -> database.createRandomBatch(List.of(
                new GeneratedOrderData("PAID", 10), new GeneratedOrderData("DONE", 777))));
        assertEquals(0, scalar("SELECT count(*) FROM orders"));
        assertEquals(0, scalar("SELECT count(*) FROM import_batch"));
        assertEquals(0, scalar("SELECT last_value FROM order_number_sequence"));
    }

    @Test
    void reservesPrefixAndEnforcesUniquenessInDatabase() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> database.createOrder("AUTO-000000000001", 0, null));
        Order order = new RandomDataSource(database).generate(1, 0, 0).getFirst();
        try (var connection = database.openConnection(); var statement = connection.prepareStatement(
                "INSERT INTO orders(order_number, amount_kopecks) VALUES (?, 0)")) {
            statement.setString(1, order.orderNumber());
            assertThrows(SQLException.class, statement::executeUpdate);
        }
        // Даже если в старой базе уже был первый номер, следующий пакет его пропустит.
        execute("UPDATE order_number_sequence SET last_value = 0");
        Order next = new RandomDataSource(Database.at(database.path())).generate(1, 0, 0).getFirst();
        assertNotEquals(order.orderNumber(), next.orderNumber());
        database.deleteOrder(next.orderId());
        Order afterDelete = new RandomDataSource(Database.at(database.path())).generate(1, 0, 0).getFirst();
        assertNotEquals(next.orderNumber(), afterDelete.orderNumber());
    }

    @Test
    void concurrentConnectionsCreateUniqueCompleteOrders() throws Exception {
        int clients = 6;
        CountDownLatch ready = new CountDownLatch(clients);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(clients)) {
            List<Future<List<Order>>> futures = new ArrayList<>();
            for (int i = 0; i < clients; i++) {
                long amount = 100 + i;
                futures.add(executor.submit(() -> {
                    Database client = Database.at(database.path());
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Не получен сигнал запуска теста");
                    }
                    return new RandomDataSource(client).generate(25, amount, amount);
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            var numbers = new HashSet<String>();
            var ids = new HashSet<Long>();
            var batches = new HashSet<Long>();
            for (int i = 0; i < clients; i++) {
                for (Order order : futures.get(i).get(20, TimeUnit.SECONDS)) {
                    assertTrue(numbers.add(order.orderNumber()));
                    assertTrue(ids.add(order.orderId()));
                    batches.add(order.batchId());
                    assertEquals(100L + i, order.amountKopecks());
                    assertEquals(order, database.findOrder(order.orderId()).orElseThrow());
                }
            }
            assertEquals(clients, batches.size());
            assertEquals(clients * 25, scalar("SELECT count(*) FROM orders"));
            assertEquals(clients * 25, scalar("SELECT sum(loaded_count) FROM import_batch"));
        }
    }

    private void execute(String sql) throws Exception {
        try (var connection = database.openConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private long scalar(String sql) throws Exception {
        try (var connection = database.openConnection(); var statement = connection.createStatement();
             var result = statement.executeQuery(sql)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }
}
