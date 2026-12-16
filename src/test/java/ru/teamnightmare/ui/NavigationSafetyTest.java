package ru.teamnightmare.ui;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import ru.teamnightmare.db.Database;
import ru.teamnightmare.validation.OrderValidator;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Контракт: ввод и навигация не сохраняют данные до явного подтверждения. */
class NavigationSafetyTest {
    @TempDir Path directory;
    private static final List<String> FORM = List.of(
            "4", "2", "A", "NEW", "1", "B", "PAID", "2",
            "1", "1", "3", "1", "5", "3", "0", "3");

    private Database database(String name) throws Exception {
        var db = Database.at(directory.resolve(name + ".db"));
        db.initialize();
        return db;
    }
    private String run(Database db, String commands) {
        return assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            var output = new StringWriter();
            new Menu(db, new BufferedReader(new StringReader(commands)), new PrintWriter(output, true)).run();
            return output.toString();
        });
    }
    private void assertNoWrites(Database db) throws Exception {
        assertEquals(0, db.countOrders());
        try (var c = db.openConnection(); var s = c.createStatement();
             var r = s.executeQuery("SELECT count(*) FROM import_batch")) {
            assertTrue(r.next());
            assertEquals(0, r.getLong(1));
        }
    }

    @TestFactory Stream<DynamicTest> cancellationAndEofAtEveryPromptNeverWrite() {
        return IntStream.rangeClosed(0, FORM.size()).boxed().flatMap(position ->
                Stream.of("/menu\n0\n", "/exit\n", "").map(ending -> DynamicTest.dynamicTest(
                        "prompt-" + position + "-" + (ending.isEmpty() ? "EOF" : ending.split("\n")[0]), () -> {
                            var db = database("cancel-" + position + "-" + ending.hashCode());
                            String prefix = String.join("\n", FORM.subList(0, position));
                            if (!prefix.isEmpty()) prefix += "\n";
                            String output = run(db, prefix + ending);
                            assertFalse(output.contains("Сортировка по"), output);
                            assertNoWrites(db);
                        })));
    }

    @Test void backEditsPriorManualFieldWithoutDuplicatingOrders() throws Exception {
        var db = database("edit");
        String output = run(db, "4\n1\nWRONG\n/back\nCORRECT\nPAID\n1,25\n1\n1\n3\n1\n1\n1\n0\n");
        assertTrue(output.contains("Назад:"), output);
        assertEquals(1, db.countOrders());
        var order = db.listOrders(10, 0).getFirst();
        assertEquals("CORRECT", order.orderNumber());
        assertEquals("PAID", order.statusCode());
        assertEquals(125, order.amountKopecks());
    }

    @Test void backAcrossStagesCanChangeSourceWithoutSavingDraft() throws Exception {
        var db = database("source-change");
        // /back at amount -> status -> number -> count -> source.
        String output = run(db, "4\n1\nDRAFT\nNEW\n/back\n/back\n/back\n/back\n3\n1\n2\n2\n1\n1\n3\n1\n1\n1\n0\n");
        assertFalse(output.contains("Ошибка"), output);
        assertEquals(1, db.countOrders());
        var saved = db.listOrders(10, 0).getFirst();
        assertTrue(saved.orderNumber().startsWith("AUTO-"));
        assertEquals(200, saved.amountKopecks());
    }

    @Test void backAtConfirmationCanEditFilterAndStillSaveOnlyOnce() throws Exception {
        var db = database("filter-edit");
        String output = run(db, "4\n1\nA\nNEW\n1\n1\n1\n3\n1\n1\n/back\n2\n3\n1\n1\n0\n");
        assertEquals(1, db.countOrders());
        assertTrue(output.contains("После отбора: 1 из 1"), output);
    }

    @Test void invalidAnswerIsNotAnExtraBackStep() throws Exception {
        var db = database("invalid-back");
        String output = run(db, "3\n1\nwrong\n/back\n2\n1\n1\n1\n1\n3\n1\n1\n1\n0\n");
        assertEquals(2, db.countOrders());
        assertTrue(output.contains("Введите неотрицательную сумму"), output);
    }

    @Test void backAtFirstPromptIsSafeAndConfirmationCanBeDeclined() throws Exception {
        var db = database("decline");
        run(db, "/back\n" + String.join("\n", FORM) + "\n0\n0\n");
        assertNoWrites(db);
    }

    @Test void cancelledFileAndRandomSourcesNeverWrite() throws Exception {
        var file = Files.writeString(directory.resolve("valid.csv"),
                "orderNumber,statusCode,amountKopecks\nA,NEW,1\n");
        for (String prefix : List.of("1\n1\n" + file + "\n", "3\n1\n0\n1\n")) {
            var db = database("source-" + prefix.hashCode());
            run(db, prefix + "1\n1\n3\n1\n1\n/menu\n0\n");
            assertNoWrites(db);
        }
    }

    @Test void confirmedFileSavesExactBatchAndDatabaseReadDoesNotResave() throws Exception {
        var file = Files.writeString(directory.resolve("confirmed.csv"),
                "orderNumber,statusCode,amountKopecks\nB,PAID,250\nA,NEW,100\n");
        var db = database("confirmed-file");
        String output = run(db, "1\n2\n" + file + "\n1\n1\n1\n1\n1\n1\n2\n2\n1\n1\n3\n1\n1\n0\n");
        assertFalse(output.contains("Ошибка"), output);
        assertEquals(2, db.countOrders());
        assertEquals("B", db.listOrders(10, 0).getFirst().orderNumber());
        assertTrue(output.indexOf("номер: A;") < output.indexOf("номер: B;"), output);
    }

    @Test void rejectsTerminalControlsFromImportsAndEscapesLegacyDatabaseValues() throws Exception {
        var db = database("terminal");
        String escape = Character.toString(27);
        assertFalse(OrderValidator.isValidInputNumber("A" + escape + "[31m"));
        assertFalse(OrderValidator.isValidInputNumber("A" + Character.toString(0x202E) + "B"));
        var file = Files.writeString(directory.resolve("control.json"),
                "[{\"orderNumber\":\"A\\u001b[31m\",\"statusCode\":\"NEW\",\"amountKopecks\":1}]");
        String output = run(db, "1\n1\n" + file + "\n0\n");
        assertTrue(output.contains("Ошибка чтения"), output);
        assertFalse(output.contains(escape), output);
        assertNoWrites(db);
        try (var c = db.openConnection(); var s = c.prepareStatement(
                "INSERT INTO orders(order_number, amount_kopecks) VALUES (?, 1)")) {
            s.setString(1, "LEGACY" + escape + "[31m");
            s.executeUpdate();
        }
        output = run(db, "2\n1\n1\n1\n1\n1\n1\n0\n");
        assertFalse(output.contains(escape), output);
        assertTrue(output.contains("LEGACY\\u001B[31m"), output);
    }

    @Test void oversizedInputIsDiscardedAndCrLfAndUnterminatedLinesWork() throws Exception {
        var db = database("long-input");
        String output = run(db, "x".repeat(ConsoleInput.MAX_LINE_LENGTH + 1) + "\r\n0");
        assertTrue(output.contains("Слишком длинный ввод"), output);
        assertNoWrites(db);
        run(db, "x".repeat(ConsoleInput.MAX_LINE_LENGTH + 1));
        assertNoWrites(db);
    }
}
