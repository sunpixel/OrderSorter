package ru.teamnightmare.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.teamnightmare.db.Database;
import java.io.*;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class MenuTest {
    @TempDir Path directory;
    @Test void cyclesAfterManualSortAndDatabaseRead() throws Exception {
        var db = Database.at(directory.resolve("menu.db"));
        db.initialize();
        String commands = "4\n2\nB\nPAID\n10\nA\nNEW\n2\n2\n1\n3\n1\n1\n1\n2\n2\n4\n2\n3\n1\n1\n0\n";
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader(commands)), new PrintWriter(text, true)).run();
        assertFalse(text.toString().contains("Ошибка"), text.toString());
        assertEquals(2, db.listOrders(10, 0).size());
        assertEquals(1000, db.listOrders(10, 0).getFirst().amountKopecks());
        assertTrue(text.toString().contains("10 руб. 00 коп."));
        assertTrue(text.toString().indexOf("номер: A") < text.toString().indexOf("номер: B"));
    }
    @Test void exampleAmountsAreGloballySortedOrExplicitlyFiltered() throws Exception {
        var db = Database.at(directory.resolve("example.db"));
        db.initialize();
        long[] amounts = {1000, 1000, 1000, 1000, 1000, 6294, 2110, 1630, 3173, 9955};
        var values = new java.util.ArrayList<ru.teamnightmare.model.InputOrder>();
        for (int i = 0; i < amounts.length; i++) values.add(new ru.teamnightmare.model.InputOrder("N-" + i, "NEW", amounts[i]));
        db.createInputBatch("MANUAL", null, values);
        for (int mode = 1; mode <= 3; mode++) {
            var text = new StringWriter();
            new Menu(db, new BufferedReader(new StringReader("2\n10\n4\n" + mode + "\n3\n1\n1\n0\n")), new PrintWriter(text, true)).run();
            String result = text.toString();
            assertFalse(result.contains("Ошибка"), result);
            assertTrue(result.contains("Сортировка по сумме"));
            assertTrue(result.indexOf("16 руб. 30 коп.") < result.indexOf("21 руб. 10 коп."));
            if (mode == 1) {
                assertTrue(result.indexOf("31 руб. 73 коп.") < result.indexOf("62 руб. 94 коп."));
            } else if (mode == 2) {
                assertTrue(result.contains("Нечётные на исходных местах"));
                assertTrue(result.indexOf("62 руб. 94 коп.") < result.indexOf("31 руб. 73 коп."));
            } else {
                assertTrue(result.contains("Оставлено чётных: 8; исключено нечётных: 2"));
                assertFalse(result.contains("31 руб. 73 коп."));
                assertFalse(result.contains("99 руб. 55 коп."));
            }
        }
    }
    @Test void rubleInputWithCommaIsStoredAsKopecks() throws Exception {
        var db = Database.at(directory.resolve("rubles.db"));
        db.initialize();
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader("4\n1\nA\nNEW\n123,45\n1\n1\n3\n1\n1\n1\n0\n")), new PrintWriter(text, true)).run();
        assertEquals(12345, db.listOrders(10, 0).getFirst().amountKopecks());
        assertTrue(text.toString().contains("123 руб. 45 коп."));
    }
    @Test void emptyDatabaseDoesNotAskForCountOrSorting() throws Exception {
        var db = Database.at(directory.resolve("empty.db"));
        db.initialize();
        assertEquals(0, db.countOrders());
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader("2\n0\n")), new PrintWriter(text, true)).run();
        String result = text.toString();
        assertTrue(result.contains("В БД пока нет заказов"));
        assertFalse(result.contains("Количество заказов"));
        assertFalse(result.contains("Алгоритмы:"));
        assertFalse(result.contains("Загружено:"));
    }
    @Test void rejectsTooLargeCountAndInvalidChoicesThenContinues() throws Exception {
        var db = Database.at(directory.resolve("invalid-input.db"));
        db.initialize();
        db.createOrder("A", 200, null);
        var text = new StringWriter();
        String commands = "abc\n-1\n9223372036854775808\n2\n2\n0\n-1\nabc\n1\n9\n1\n1\n3\nwrong\n0\n2\n1\n0\n";
        new Menu(db, new BufferedReader(new StringReader(commands)), new PrintWriter(text, true)).run();
        String result = text.toString();
        assertTrue(result.contains("В БД заказов: 1"));
        assertTrue(result.contains("Количество заказов (1–1)"));
        assertTrue(result.contains("Введите целое число"));
        assertTrue(result.contains("по убыванию."));
        assertTrue(result.contains("номер: A"));
        assertFalse(result.contains("Ошибка"), result);
    }
    @Test void allAlgorithmsFieldsAndDirectionsAreIndependent() throws Exception {
        var db = Database.at(directory.resolve("directions.db"));
        db.initialize();
        db.createInputBatch("MANUAL", null, java.util.List.of(
                new ru.teamnightmare.model.InputOrder("C", "PAID", 2),
                new ru.teamnightmare.model.InputOrder("A", "DONE", 100),
                new ru.teamnightmare.model.InputOrder("B", "NEW", 50)));
        String[][] ascending = {{"A", "B", "C"}, {"B", "C", "A"}, {"C", "B", "A"}};
        for (int algorithm = 1; algorithm <= 4; algorithm++) {
            for (int field = 1; field <= 3; field++) {
                for (int direction = 1; direction <= 2; direction++) {
                    var text = new StringWriter();
                    String commands = "2\n3\n" + algorithm + "\n1\n" + field + "\n" + direction + "\n1\n0\n";
                    new Menu(db, new BufferedReader(new StringReader(commands)), new PrintWriter(text, true)).run();
                    String result = text.toString();
                    String[] expected = ascending[field - 1];
                    int previous = -1;
                    for (int i = 0; i < expected.length; i++) {
                        int index = direction == 1 ? i : expected.length - i - 1;
                        int position = result.indexOf("номер: " + expected[index] + ";");
                        assertTrue(position > previous, result);
                        previous = position;
                    }
                    assertTrue(result.contains(direction == 1 ? "по возрастанию." : "по убыванию."));
                }
            }
        }
    }
    @Test void descendingEvenModesPreserveOrExcludeOddOrders() throws Exception {
        var db = Database.at(directory.resolve("descending-even.db"));
        db.initialize();
        db.createInputBatch("MANUAL", null, java.util.List.of(
                new ru.teamnightmare.model.InputOrder("A", "NEW", 2),
                new ru.teamnightmare.model.InputOrder("ODD", "NEW", 3),
                new ru.teamnightmare.model.InputOrder("B", "NEW", 100)));
        for (int mode = 2; mode <= 3; mode++) {
            var text = new StringWriter();
            new Menu(db, new BufferedReader(new StringReader("2\n3\n4\n" + mode + "\n3\n2\n1\n0\n")), new PrintWriter(text, true)).run();
            String result = text.toString();
            assertTrue(result.indexOf("номер: B;") < result.indexOf("номер: A;"));
            if (mode == 2) {
                assertTrue(result.indexOf("номер: B;") < result.indexOf("номер: ODD;"));
                assertTrue(result.indexOf("номер: ODD;") < result.indexOf("номер: A;"));
            } else assertFalse(result.contains("номер: ODD;"));
        }
    }
    @Test void emptyFilterShowsExplanationInsteadOfSortedResult() throws Exception {
        var db = Database.at(directory.resolve("no-even.db"));
        db.initialize();
        db.createOrder("ODD", 3, null);
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader("2\n1\n1\n3\n3\n1\n1\n0\n")), new PrintWriter(text, true)).run();
        assertTrue(text.toString().contains("Заказов с чётной суммой нет"));
        assertFalse(text.toString().contains("Весь показанный список упорядочен"));
        assertEquals(1, db.countOrders());
    }
    @Test void valueConditionIsIndependentOfSortFieldAndDirection() throws Exception {
        var db = Database.at(directory.resolve("value-condition.db"));
        db.initialize();
        db.createInputBatch("MANUAL", null, java.util.List.of(
                new ru.teamnightmare.model.InputOrder("A", "NEW", 10000),
                new ru.teamnightmare.model.InputOrder("C", "PAID", 20000),
                new ru.teamnightmare.model.InputOrder("B", "DONE", 30000)));
        var text = new StringWriter();
        // По номеру убыванию; условие — сумма от 200 руб. включительно.
        new Menu(db, new BufferedReader(new StringReader("2\n3\n2\n1\n1\n2\n3\n3\n200\n0\n")), new PrintWriter(text, true)).run();
        String result = text.toString();
        assertTrue(result.contains("После отбора: 2 из 3"));
        assertFalse(result.contains("номер: A;"));
        assertTrue(result.indexOf("номер: C;") < result.indexOf("номер: B;"));
        assertEquals(3, db.countOrders());
    }
    @Test void noMatchesReturnToMainMenu() throws Exception {
        var db = Database.at(directory.resolve("no-matches.db"));
        db.initialize();
        db.createOrder("A", 100, null);
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader("2\n1\n1\n1\n3\n1\n2\n3\n500\n0\n")), new PrintWriter(text, true)).run();
        assertTrue(text.toString().contains("По заданному условию заказов нет"));
        assertFalse(text.toString().contains("номер: A;"));
        assertEquals(1, db.countOrders());
    }
    @Test void brokenConsoleDoesNotRetryForever() throws Exception {
        var db = Database.at(directory.resolve("broken.db"));
        db.initialize();
        var reader = new BufferedReader(new StringReader(""));
        reader.close();
        var menu = new Menu(db, reader, new PrintWriter(new StringWriter()));
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(2), () ->
                assertThrows(ConsoleInput.ReadFailure.class, menu::run));
    }
    @Test void malformedFileReturnsToMenuWithoutSaving() throws Exception {
        var db = Database.at(directory.resolve("bad-file.db"));
        db.initialize();
        var path = java.nio.file.Files.writeString(directory.resolve("bad.csv"),
                "orderNumber,statusCode,amountKopecks\n\"unclosed,NEW,1");
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader("1\n1\n" + path + "\n0\n")), new PrintWriter(text, true)).run();
        assertTrue(text.toString().contains("Ошибка чтения"));
        assertTrue(db.listOrders(10, 0).isEmpty());
    }
    @Test void eofAbortsManualFormWithoutWriting() throws Exception {
        var db = Database.at(directory.resolve("eof.db"));
        db.initialize();
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader("4\n2\nX\nNEW\n1\n")), new PrintWriter(text, true)).run();
        assertTrue(db.listOrders(10, 0).isEmpty());
        assertTrue(text.toString().contains("Ввод завершён"));
    }
}
