package ru.teamnightmare.source;

import ru.teamnightmare.model.Order;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

/** Источник возвращает ровно запрошенное число проверенных заказов либо сообщает об ошибке. */
@FunctionalInterface
public interface DataSource {
    List<Order> load(int count) throws IOException, SQLException;
}
