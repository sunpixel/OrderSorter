package ru.teamnightmare.source;

import ru.teamnightmare.db.Database;
import ru.teamnightmare.model.Order;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/** Чтение существующих заказов без повторного сохранения и изменения их ID. */
public final class DatabaseDataSource implements DataSource {
    private final Database database;
    public DatabaseDataSource(Database database) { this.database = Objects.requireNonNull(database); }
    @Override public List<Order> load(int count) throws SQLException { return database.readOrders(count); }
}
