package ru.teamnightmare.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.teamnightmare.model.Order;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ResultFileWriterTest {
    @TempDir
    Path tempDir;

    @Test
    void shouldCreateFileAndAppendFormattedValues() throws Exception {
        Path file = tempDir.resolve("nested/results.txt");

        ResultFileWriter.append(file, List.of(10, 20), value -> "Значение: " + value);
        ResultFileWriter.append(file, List.of(30), value -> "Значение: " + value);

        assertEquals(List.of("Значение: 10", "Значение: 20", "Значение: 30"),
                Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    @Test
    void shouldWriteOrders() throws Exception {
        Path file = tempDir.resolve("orders.txt");
        Order order = new Order(1L, "ORD-1", "NEW", 1500L, null,
                OffsetDateTime.parse("2026-12-01T10:00:00Z"),
                OffsetDateTime.parse("2026-12-01T10:00:00Z"));

        ResultFileWriter.appendOrders(file, List.of(order));

        assertEquals("ID=1; номер=ORD-1; статус=NEW; сумма=1500 коп.",
                Files.readString(file, StandardCharsets.UTF_8).trim());
    }

    @Test
    void shouldWriteCustomOrderListUsingBothEntryPoints() throws Exception {
        var orders = new ru.teamnightmare.collection.CustomOrderList();
        orders.add(new Order(1L, "ORD-1", "NEW", 1500L, null, null, null));
        Path file = tempDir.resolve("custom.txt");

        ResultFileWriter.appendOrders(file, orders);
        ResultFileWriter.append(file, orders, Order::orderNumber);

        assertEquals(List.of("ID=1; номер=ORD-1; статус=NEW; сумма=1500 коп.", "ORD-1"),
                Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    @Test
    void shouldRejectNullArguments() {
        Path file = tempDir.resolve("null.txt");
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> ResultFileWriter.append(null, List.of(1), Object::toString));
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> ResultFileWriter.append(file, null, Object::toString));
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> ResultFileWriter.append(file, List.of(1), null));
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> ResultFileWriter.append(file, List.of(1), value -> null));
    }

    @Test
    void shouldSeparateAppendedRecordsWithoutAddingBlankLines() throws Exception {
        Path file = tempDir.resolve("existing.txt");
        for (String ending : List.of("", "\n", "\r\n", "\r")) {
            Files.writeString(file, "Предыдущая запись" + ending, StandardCharsets.UTF_8);
            ResultFileWriter.append(file, List.of("Новая запись"), value -> value);
            assertEquals(List.of("Предыдущая запись", "Новая запись"),
                    Files.readAllLines(file, StandardCharsets.UTF_8));
        }
    }

    @Test
    void shouldLeaveExistingFileUnchangedForEmptyInput() throws Exception {
        Path file = tempDir.resolve("unchanged.txt");
        Files.writeString(file, "Без завершающего перевода строки", StandardCharsets.UTF_8);
        ResultFileWriter.append(file, List.of(), Object::toString);
        assertEquals("Без завершающего перевода строки", Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void shouldCreateEmptyFileForEmptyCollection() throws Exception {
        Path file = tempDir.resolve("empty.txt");
        ResultFileWriter.append(file, List.of(), Object::toString);
        assertFalse(Files.notExists(file));
        assertEquals(0, Files.size(file));
    }
}
