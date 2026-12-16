package ru.teamnightmare.io;

import ru.teamnightmare.model.Order;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.function.Function;

/** Записывает результаты в UTF-8, добавляя строки в конец файла. */
public final class ResultFileWriter {
    private ResultFileWriter() {
    }

    /**
     * Замечание: Collection<T> исключает CustomOrderList, используемый в меню.
     * Исправление: Iterable<T> поддерживает и собственный список, и обычные коллекции.
     * Добавляет элементы коллекции в файл. Каждый элемент записывается отдельной строкой.
     * Замечание: без проверки конца файла первая новая запись может склеиться с предыдущей.
     * Исправление: добавляем разделитель перед первой записью, если файл не заканчивается CR/LF.
     * Формат строки задаётся переданной функцией.
     */
    public static <T> void append(Path file, Iterable<T> values,
                                  Function<? super T, String> formatter) throws IOException {
        Objects.requireNonNull(file, "Путь к файлу не должен быть null");
        Objects.requireNonNull(values, "Коллекция не должна быть null");
        Objects.requireNonNull(formatter, "Форматтер не должен быть null");

        Path absolutePath = file.toAbsolutePath();
        Path parent = absolutePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (BufferedWriter writer = Files.newBufferedWriter(
                absolutePath,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.APPEND)) {
            boolean needsSeparator = needsLineSeparator(absolutePath);
            for (T value : values) {
                String line = Objects.requireNonNull(formatter.apply(value),
                        "Форматтер не должен возвращать null");
                if (needsSeparator) {
                    writer.newLine();
                    needsSeparator = false;
                }
                writer.write(line);
                writer.newLine();
            }
        }
    }

    private static boolean needsLineSeparator(Path file) throws IOException {
        try (var channel = Files.newByteChannel(file, StandardOpenOption.READ)) {
            long size = channel.size();
            if (size == 0) return false;
            channel.position(size - 1);
            var lastByte = java.nio.ByteBuffer.allocate(1);
            if (channel.read(lastByte) != 1) {
                throw new IOException("Не удалось прочитать конец файла результатов");
            }
            byte value = lastByte.get(0);
            return value != '\n' && value != '\r';
        }
    }

    /**
     * Замечание: db.Order в проекте отсутствует; правильный импорт — model.Order.
     * Исправление применено; Iterable<Order> также позволяет передавать CustomOrderList.
     * Стандартное текстовое представление заказа для файла результатов.
     * Это отчёт для чтения человеком, а не формат импорта OrderFileReader.
     */
    public static void appendOrders(Path file, Iterable<Order> orders) throws IOException {
        append(file, orders, order -> String.format(
                "ID=%d; номер=%s; статус=%s; сумма=%d коп.",
                order.orderId(), order.orderNumber(), order.statusCode(), order.amountKopecks()));
    }
}
