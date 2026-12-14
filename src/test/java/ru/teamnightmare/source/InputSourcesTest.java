package ru.teamnightmare.source;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.teamnightmare.db.Database;
import ru.teamnightmare.model.InputOrder;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class InputSourcesTest {
    @TempDir Path directory;
    private Database database() throws SQLException {
        var database = Database.at(directory.resolve("test.db"));
        database.initialize();
        return database;
    }
    @Test void manualAndDatabaseSourcesPreserveStatusAndId() throws Exception {
        var db = database();
        var created = new ManualDataSource(db, index -> new InputOrder("Н-" + index, "PAID", index)).load(3);
        assertEquals("PAID", created.getFirst().statusCode());
        assertNotNull(created.getFirst().batchId());
        assertEquals(created, new DatabaseDataSource(db).load(3));
        assertThrows(IllegalArgumentException.class, () -> new DatabaseDataSource(db).load(4));
    }
    @Test void cancelledFormDoesNotSavePartialData() throws Exception {
        var db = database();
        var source = new ManualDataSource(db, index -> {
            if (index == 2) throw new IOException("Ввод завершён");
            return new InputOrder("X", "NEW", 1);
        });
        assertThrows(IOException.class, () -> source.load(3));
        assertTrue(db.listOrders(10, 0).isEmpty());
    }
    @Test void fileLengthMustMatchAndImportPreservesFields() throws Exception {
        var db = database();
        Path file = Files.writeString(directory.resolve("orders.csv"), "orderNumber,statusCode,amountKopecks\nA,SHIPPED,2\nB,DONE,3\n");
        var source = new FileDataSource(db, file);
        assertThrows(IllegalArgumentException.class, () -> source.load(1));
        assertTrue(db.listOrders(10, 0).isEmpty());
        var orders = source.load(2);
        assertEquals("SHIPPED", orders.getFirst().statusCode());
        assertEquals("B", orders.getLast().orderNumber());
    }
    @Test void databaseFailureRollsBackWholeInputBatch() throws Exception {
        var db = database();
        try (var connection = db.openConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER reject_second BEFORE INSERT ON orders WHEN NEW.order_number = 'B' BEGIN SELECT RAISE(ABORT, 'Отклонено'); END");
        }
        assertThrows(SQLException.class, () -> db.createInputBatch("MANUAL", null,
                List.of(new InputOrder("A", "NEW", 1), new InputOrder("B", "PAID", 2))));
        assertTrue(db.listOrders(10, 0).isEmpty());
        try (var connection = db.openConnection(); var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT count(*) FROM import_batch")) {
            assertTrue(result.next());
            assertEquals(0, result.getInt(1));
        }
    }
}
