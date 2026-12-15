package ru.teamnightmare.ui;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.function.Predicate;
import ru.teamnightmare.validation.OrderValidator;

/** Повторяет запрос при неверном значении; конец потока завершает форму, а не зацикливает её. */
public final class ConsoleInput {
    private final BufferedReader reader;
    private final PrintWriter output;
    public ConsoleInput(BufferedReader reader, PrintWriter output) {
        this.reader = reader;
        this.output = output;
    }
    /** Сбой консоли не является ошибкой импортируемого файла и не должен повторяться в цикле. */
    public static final class ReadFailure extends IOException {
        public ReadFailure(IOException cause) { super("Не удалось прочитать консольный ввод", cause); }
    }
    public String text(String prompt) throws IOException {
        output.print(prompt);
        output.flush();
        String line;
        try { line = reader.readLine(); }
        catch (IOException exception) { throw new ReadFailure(exception); }
        if (line == null) throw new EOFException("Ввод завершён");
        return line;
    }
    public String validated(String prompt, Predicate<String> valid, String error) throws IOException {
        while (true) {
            String value = text(prompt);
            if (valid.test(value)) return value;
            output.println(error);
        }
    }
    public int choice(String prompt, int minimum, int maximum) throws IOException {
        return Integer.parseInt(validated(prompt, value -> {
            if (!OrderValidator.isValidAmountText(value)) return false;
            long parsed = Long.parseLong(value);
            return parsed >= minimum && parsed <= maximum;
        }, "Введите целое число от " + minimum + " до " + maximum));
    }
    public long amount(String prompt) throws IOException {
        return Money.parseRubles(validated(prompt, Money::isValidRubles,
                "Введите неотрицательную сумму в рублях, например 123,45; максимум 92233720368547758,07"));
    }
}
