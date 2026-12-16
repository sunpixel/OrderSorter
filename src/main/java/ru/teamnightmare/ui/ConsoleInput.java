package ru.teamnightmare.ui;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import ru.teamnightmare.validation.OrderValidator;

/** Проверка ввода и навигация по форме без выполнения её побочных эффектов. */
public final class ConsoleInput {
    public static final int MAX_LINE_LENGTH = 4096;
    private final BufferedReader reader;
    private final PrintWriter output;
    private List<String> answers;
    private int cursor;

    public ConsoleInput(BufferedReader reader, PrintWriter output) {
        this.reader = reader;
        this.output = output;
    }

    public static final class ReadFailure extends IOException {
        public ReadFailure(IOException cause) { super("Не удалось прочитать консольный ввод", cause); }
    }
    public static final class Cancelled extends RuntimeException { }
    public static final class Exit extends RuntimeException { }
    private static final class Back extends RuntimeException { }
    @FunctionalInterface public interface Form<T> {
        T read() throws IOException, SQLException;
    }

    /**
     * Форма может воспроизводиться при /back: внутри разрешены только чтение и подготовка.
     * Сохранение в БД, запись файлов и запуск задач выполняются ПОСЛЕ возврата из wizard.
     * Неверный ответ не включается в историю; /back редактирует предыдущий верный ответ.
     */
    public <T> T wizard(Form<T> form) throws IOException, SQLException {
        if (answers != null) throw new IllegalStateException("Вложенные формы не поддерживаются");
        answers = new ArrayList<>();
        try {
            while (true) {
                cursor = 0;
                try { return form.read(); }
                catch (Back back) {
                    if (!answers.isEmpty()) answers.removeLast();
                    output.println("Назад: предыдущий ответ можно изменить; последующие ответы будут запрошены заново.");
                }
            }
        } finally {
            answers = null;
            cursor = 0;
        }
    }

    public String text(String prompt) throws IOException {
        if (answers != null && cursor < answers.size()) return answers.get(cursor++);
        while (true) {
            output.print(prompt);
            output.flush();
            String line = boundedLine();
            if (line == null) {
                output.println("Слишком длинный ввод: максимум " + MAX_LINE_LENGTH + " символов.");
                continue;
            }
            switch (line) {
                case "/back" -> throw new Back();
                case "/menu" -> throw new Cancelled();
                case "/exit" -> throw new Exit();
                default -> { }
            }
            if (answers != null) {
                answers.add(line);
                cursor++;
            }
            return line;
        }
    }

    /** Читает и отбрасывает слишком длинную строку, не выделяя память под весь ввод. */
    private String boundedLine() throws IOException {
        var value = new StringBuilder();
        boolean tooLong = false;
        boolean hasInput = false;
        try {
            while (true) {
                int ch = reader.read();
                if (ch == -1) {
                    if (!hasInput) throw new EOFException("Ввод завершён");
                    break;
                }
                hasInput = true;
                if (ch == '\n') break;
                if (ch == '\r') {
                    reader.mark(1);
                    if (reader.read() != '\n') reader.reset();
                    break;
                }
                if (value.length() < MAX_LINE_LENGTH) value.append((char) ch);
                else tooLong = true;
            }
        } catch (EOFException exception) { throw exception; }
        catch (IOException exception) { throw new ReadFailure(exception); }
        return tooLong ? null : value.toString();
    }

    public String validated(String prompt, Predicate<String> valid, String error) throws IOException {
        while (true) {
            String value = text(prompt);
            if (valid.test(value)) return value;
            if (answers != null) answers.remove(--cursor);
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
