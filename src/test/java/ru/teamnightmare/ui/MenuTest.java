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
        String commands = "4\n2\nB\nPAID\n10\nA\nNEW\n2\n2\n1\n3\n2\n2\n4\n2\n0\n";
        var text = new StringWriter();
        new Menu(db, new BufferedReader(new StringReader(commands)), new PrintWriter(text, true)).run();
        assertFalse(text.toString().contains("Ошибка"), text.toString());
        assertEquals(2, db.listOrders(10, 0).size());
        assertTrue(text.toString().indexOf("номер: A") < text.toString().indexOf("номер: B"));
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
