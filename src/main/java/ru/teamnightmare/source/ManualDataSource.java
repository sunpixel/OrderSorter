package ru.teamnightmare.source;

import ru.teamnightmare.db.Database;
import ru.teamnightmare.model.InputOrder;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.validation.OrderValidator;
import java.util.List;
import java.util.Objects;
import java.util.ArrayList;
import java.sql.SQLException;
import java.io.IOException;

/** Форма отделена от сохранения: ошибку/отмену ввода можно обработать без частичной записи. */
public final class ManualDataSource implements DataSource {
    @FunctionalInterface public interface Form { InputOrder read(int position) throws IOException; }
    private final Database database;
    private final Form form;
    public ManualDataSource(Database database, Form form) {
        this.database = Objects.requireNonNull(database);
        this.form = Objects.requireNonNull(form);
    }
    @Override public List<Order> load(int count) throws IOException, SQLException {
        OrderValidator.validateCount(count);
        List<InputOrder> values = new ArrayList<>(count);
        for (int i = 0; i < count; i++) values.add(Objects.requireNonNull(form.read(i + 1), "Форма не вернула заказ"));
        return database.createInputBatch("MANUAL", null, values);
    }
}
