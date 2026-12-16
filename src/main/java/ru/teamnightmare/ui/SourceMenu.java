package ru.teamnightmare.ui;

import ru.teamnightmare.db.Database;
import ru.teamnightmare.io.OrderFileReader;
import ru.teamnightmare.model.InputOrder;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.model.OrderBuilder;
import ru.teamnightmare.source.*;
import ru.teamnightmare.validation.OrderValidator;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Подготавливает источник без записи в БД; сохранение выполняется после подтверждения. */
public final class SourceMenu {
    private final Database database;
    private final ConsoleInput input;
    private final PrintWriter output;
    public SourceMenu(Database database, ConsoleInput input, PrintWriter output) {
        this.database = database;
        this.input = input;
        this.output = output;
    }
    public record PreparedSource(int count, boolean savesOrders, String description, DataSource source) {
        public List<Order> load() throws IOException, SQLException { return source.load(count); }
    }
    public PreparedSource prepare(int source) throws IOException, SQLException {
        if (source < 1 || source > 4) throw new IllegalArgumentException("Неизвестный источник");
        int maximum = OrderValidator.MAX_BATCH_SIZE;
        if (source == 2) {
            long available = database.countOrders();
            if (available == 0) {
                output.println("В БД пока нет заказов. Сначала загрузите файл, создайте случайные заказы или заполните форму.");
                throw new ConsoleInput.Cancelled();
            }
            maximum = (int) Math.min(available, maximum);
            output.println("В БД заказов: " + available + ". За одну операцию можно загрузить до " + maximum + ".");
        }
        int count = input.choice("Количество заказов (1–" + maximum + "): ", 1, maximum);
        return switch (source) {
            case 1 -> {
                Path path = Path.of(input.text("Путь к TXT/CSV/JSON: "));
                // Файл читается один раз: подтверждаем и сохраняем одну и ту же проверенную копию.
                var values = new OrderFileReader().read(path);
                if (values.size() != count) throw new IllegalArgumentException("Количество записей файла не совпадает с выбранной длиной");
                yield new PreparedSource(count, true, "файл", ignored ->
                        database.createInputBatch("FILE", path.getFileName().toString(), values));
            }
            case 2 -> new PreparedSource(count, false, "БД", new DatabaseDataSource(database));
            case 3 -> new PreparedSource(count, true, "случайная генерация", random());
            case 4 -> {
                List<InputOrder> values = new ArrayList<>(count);
                for (int i = 1; i <= count; i++) values.add(manual(i));
                var snapshot = List.copyOf(values);
                yield new PreparedSource(count, true, "ручной ввод", ignored ->
                        database.createInputBatch("MANUAL", null, snapshot));
            }
            default -> throw new IllegalArgumentException("Неизвестный источник");
        };
    }
    private DataSource random() throws IOException {
        long minimum = input.amount("Минимальная сумма, руб. (например 10,50): ");
        long maximum = Money.parseRubles(input.validated("Максимальная сумма, руб.: ",
                value -> Money.isValidRubles(value) && Money.parseRubles(value) >= minimum,
                "Введите корректную сумму; максимум не должен быть меньше минимума"));
        var generator = new RandomDataSource(database);
        return count -> generator.generate(count, minimum, maximum);
    }
    private InputOrder manual(int position) throws IOException {
        output.println("Заказ №" + position);
        String number = input.validated("Номер: ", OrderValidator::isValidInputNumber,
                "Нужно 1–64 видимых символа без пробелов; AUTO- зарезервирован");
        String status = input.validated("Статус " + OrderValidator.STATUS_CODES + ": ",
                OrderValidator::isValidStatus, "Выберите код статуса из списка");
        long amount = input.amount("Сумма, руб. (например 123,45): ");
        var data = new OrderBuilder().orderNumber(number).amountKopecks(amount).build();
        return new InputOrder(data.orderNumber(), status, data.amountKopecks());
    }
}
