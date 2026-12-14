package ru.teamnightmare.source;

import ru.teamnightmare.db.Database;
import ru.teamnightmare.io.OrderFileReader;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.validation.OrderValidator;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.io.IOException;
import java.sql.SQLException;

/** Весь файл проверяется до записи. Длина файла должна точно совпадать с выбранной. */
public final class FileDataSource implements DataSource {
    private final Database database;
    private final Path path;
    public FileDataSource(Database database, Path path) {
        this.database = Objects.requireNonNull(database);
        this.path = Objects.requireNonNull(path);
    }
    @Override public List<Order> load(int count) throws IOException, SQLException {
        OrderValidator.validateCount(count);
        var values = new OrderFileReader().read(path);
        if (values.size() != count) throw new IllegalArgumentException("Количество записей файла не совпадает с выбранной длиной");
        return database.createInputBatch("FILE", path.getFileName().toString(), values);
    }
}
