package ru.teamnightmare;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.teamnightmare.db.Database;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Запускает настоящий Main в отдельной JVM: stdin, stdout, exit code и сохранённые данные. */
class MainProcessTest {
    @TempDir Path directory;

    private record Result(int exitCode, String output, Database database) { }

    private Result launch(String name, String commands) throws Exception {
        Path db = directory.resolve("with spaces/" + name + ".db");
        Path output = directory.resolve(name + ".log");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        var builder = new ProcessBuilder(java, "-cp", classpath, "ru.teamnightmare.Main");
        builder.environment().put("DB_PATH", db.toString());
        builder.redirectErrorStream(true);
        builder.redirectOutput(output.toFile());
        Process process = builder.start();
        try {
            try (var stdin = process.getOutputStream()) {
                stdin.write(commands.getBytes(StandardCharsets.UTF_8));
            }
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Main did not terminate");
            String text = Files.readString(output, StandardCharsets.UTF_8);
            assertFalse(text.contains("Exception in thread"), text);
            return new Result(process.exitValue(), text, Database.at(db));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                assertTrue(process.waitFor(5, TimeUnit.SECONDS), "Could not stop Main");
            }
        }
    }

    @Test void manualSortThenDatabaseReadPreservesStoredOrderAndDoesNotResave() throws Exception {
        var result = launch("manual", "4\n2\nB\nPAID\n10\nA\nNEW\n2\n2\n1\n3\n1\n1\n1\n2\n2\n1\n1\n3\n1\n1\n0\n");
        assertEquals(0, result.exitCode());
        assertFalse(result.output().contains("Ошибка"), result.output());
        assertTrue(result.output().indexOf("номер: A;") < result.output().indexOf("номер: B;"));
        assertEquals(2, result.database().countOrders());
        assertEquals("B", result.database().listOrders(10, 0).getFirst().orderNumber());
    }

    @Test void confirmedGenerationHonorsEqualInclusiveBounds() throws Exception {
        var result = launch("random", "3\n3\n1,23\n1,23\n1\n1\n3\n1\n1\n1\n0\n");
        assertEquals(0, result.exitCode());
        assertEquals(3, result.database().countOrders());
        for (var order : result.database().listOrders(10, 0)) {
            assertEquals(123, order.amountKopecks());
            assertTrue(order.orderNumber().startsWith("AUTO-"));
        }
    }

    @Test void fileImportUsesKopecksAndRequiresConfirmation() throws Exception {
        Path file = Files.writeString(directory.resolve("orders.csv"),
                "orderNumber,statusCode,amountKopecks\nA,NEW,123\n");
        var result = launch("file", "1\n1\n" + file + "\n1\n1\n3\n1\n1\n1\n0\n");
        assertEquals(0, result.exitCode());
        assertEquals(123, result.database().listOrders(10, 0).getFirst().amountKopecks());
        assertTrue(result.output().contains("1 руб. 23 коп."));
    }

    @Test void backEditsPreviousAnswerInRealProcess() throws Exception {
        var result = launch("back", "4\n1\nWRONG\n/back\nRIGHT\nNEW\n1\n1\n1\n3\n1\n1\n1\n0\n");
        assertEquals(0, result.exitCode());
        assertEquals(1, result.database().countOrders());
        assertEquals("RIGHT", result.database().listOrders(10, 0).getFirst().orderNumber());
    }

    @Test void eofAfterCompletedFormDoesNotSave() throws Exception {
        var result = launch("eof", "4\n1\nUNCONFIRMED\nNEW\n1\n");
        assertEquals(0, result.exitCode());
        assertEquals(0, result.database().countOrders());
        assertTrue(result.output().contains("Незавершённая операция не сохранена"));
    }

    @Test void menuAndExitAreRecognizedAtAmountPrompt() throws Exception {
        for (String command : new String[]{"/menu\n0\n", "/exit\n"}) {
            var result = launch("cancel-" + command.hashCode(), "3\n1\n" + command);
            assertEquals(0, result.exitCode());
            assertEquals(0, result.database().countOrders());
            assertFalse(result.output().contains("Введите неотрицательную сумму"));
        }
    }

    @Test void invalidValuesAndEmptyDatabaseRecoverWithoutCrash() throws Exception {
        var result = launch("empty", "abc\n9223372036854775808\n2\n0\n");
        assertEquals(0, result.exitCode());
        assertEquals(0, result.database().countOrders());
        assertTrue(result.output().contains("Введите целое число"));
        assertTrue(result.output().contains("В БД пока нет заказов"));
    }

    @Test void terminalControlImportIsRejectedInRealProcess() throws Exception {
        Path file = Files.writeString(directory.resolve("terminal.json"),
                "[{\"orderNumber\":\"A\\u001b[31m\",\"statusCode\":\"NEW\",\"amountKopecks\":1}]");
        var result = launch("terminal", "1\n1\n" + file + "\n0\n");
        assertEquals(0, result.exitCode());
        assertEquals(0, result.database().countOrders());
        assertTrue(result.output().contains("Ошибка чтения"));
        assertFalse(result.output().contains(Character.toString(27)));
    }
}
