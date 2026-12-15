package ru.teamnightmare.ui;

import ru.teamnightmare.db.Database;
import ru.teamnightmare.model.InputOrder;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.model.OrderBuilder;
import ru.teamnightmare.source.*;
import ru.teamnightmare.validation.OrderValidator;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

/** Выбор одного из четырёх источников и форма ручного ввода. */
public final class SourceMenu {
    private final Database database;
    private final ConsoleInput input;
    private final PrintWriter output;
    public SourceMenu(Database database, ConsoleInput input, PrintWriter output) {
        this.database = database;
        this.input = input;
        this.output = output;
    }
    public List<Order> load(int source) throws IOException, SQLException {
        if (source < 1 || source > 4) throw new IllegalArgumentException("Неизвестный источник");
        int maximum = OrderValidator.MAX_BATCH_SIZE;
        if (source == 2) {
            long available = database.countOrders();
            if (available == 0) {
                output.println("В БД пока нет заказов. Сначала загрузите файл, создайте случайные заказы или заполните форму.");
                return List.of();
            }
            maximum = (int) Math.min(available, maximum);
            output.println("В БД заказов: " + available + ". За одну операцию можно загрузить до " + maximum + ".");
        }
        int count = input.choice("Количество заказов (1–" + maximum + "): ", 1, maximum);
        DataSource selected = switch (source) {
            case 1 -> new FileDataSource(database, Path.of(input.text("Путь к TXT/CSV/JSON: ")));
            case 2 -> new DatabaseDataSource(database);
            case 3 -> random();
            case 4 -> new ManualDataSource(database, this::manual);
            default -> throw new IllegalArgumentException("Неизвестный источник");
        };
        return selected.load(count);
    }
    private DataSource random() throws IOException {
        long minimum = input.amount("Минимальная сумма, руб. (например 10,50): ");
        long maximum;
        do {
            maximum = input.amount("Максимальная сумма, руб.: ");
            if (maximum < minimum) output.println("Максимум не должен быть меньше минимума");
        } while (maximum < minimum);
        final long upper = maximum;
        var generator = new RandomDataSource(database);
        return count -> generator.generate(count, minimum, upper);
    }
    private InputOrder manual(int position) throws IOException {
        output.println("Заказ №" + position);
        String number = input.validated("Номер: ", OrderValidator::isValidInputNumber,
                "Нужно 1–64 символа без пробелов; AUTO- зарезервирован");
        String status = input.validated("Статус " + OrderValidator.STATUS_CODES + ": ",
                OrderValidator::isValidStatus, "Выберите код статуса из списка");
        long amount = input.amount("Сумма, руб. (например 123,45): ");
        // Builder коллеги сохраняет контракт NEW. Статус формы передаётся отдельным DTO,
        // чтобы не менять поведение интегрированного кода без согласования с автором.
        var data = new OrderBuilder().orderNumber(number).amountKopecks(amount).build();
        return new InputOrder(data.orderNumber(), status, data.amountKopecks());
    }
}
