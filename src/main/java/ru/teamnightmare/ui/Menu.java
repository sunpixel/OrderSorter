package ru.teamnightmare.ui;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.comparator.*;
import ru.teamnightmare.db.Database;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.strategy.*;
import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.Comparator;

/** Циклическое консольное меню: источники, алгоритм, поле и режим сортировки. */
public final class Menu {
    private final ConsoleInput input;
    private final PrintWriter output;
    private final SourceMenu sources;
    public Menu(Database database, BufferedReader reader, PrintWriter output) {
        this.output = output;
        this.input = new ConsoleInput(reader, output);
        this.sources = new SourceMenu(database, input, output);
    }
    public void run() throws IOException {
        while (true) {
            try {
                output.println("\nИсточники: 1 — файл; 2 — БД; 3 — случайная генерация; 4 — ручная форма; 0 — выход");
                int source = input.choice("Источник: ", 0, 4);
                if (source == 0) return;
                var loaded = sources.load(source);
                var orders = new CustomOrderList();
                loaded.stream().forEachOrdered(orders::add);
                output.println("Загружено: " + orders.size() + ". Изменение порядка выполняется в памяти, не в таблице orders.");
                output.println("Алгоритмы: 1 — пузырьком; 2 — вставками; 3 — выбором; 4 — чётно-нечётный");
                SortStrategy strategy = switch (input.choice("Алгоритм: ", 1, 4)) {
                    case 1 -> new BubbleSort();
                    case 2 -> new InsertionSort();
                    case 3 -> new SelectionSort();
                    default -> new EvenOddSort();
                };
                int mode = input.choice("Режим: 1 — все заказы; 2 — только чётные суммы (по сумме): ", 1, 2);
                Comparator<Order> comparator;
                if (mode == 2) {
                    strategy = new EvenValuesSort(strategy);
                    comparator = new OrderAmountKopecksComparator();
                } else {
                    comparator = switch (input.choice("Поле: 1 — номер; 2 — статус; 3 — сумма: ", 1, 3)) {
                        case 1 -> new OrderNumberComparator();
                        case 2 -> new OrderStatusComparator();
                        default -> new OrderAmountKopecksComparator();
                    };
                }
                strategy.sort(orders, comparator);
                output.println("Результат по возрастанию:");
                for (var order : orders) output.printf("ID: %d; номер: %s; статус: %s; сумма: %d коп.%n",
                        order.orderId(), order.orderNumber(), order.statusCode(), order.amountKopecks());
                output.flush();
            } catch (EOFException exception) {
                output.println("\nВвод завершён. Выход.");
                output.flush();
                return;
            } catch (ConsoleInput.ReadFailure exception) {
                // Не повторяем чтение неисправной консоли: иначе получится бесконечный поток ошибок.
                throw exception;
            } catch (IllegalArgumentException | IllegalStateException exception) {
                output.println("Ошибка ввода: " + exception.getMessage());
            } catch (SQLException exception) {
                output.println("Ошибка SQLite. Код: " + exception.getErrorCode() + ". Проверьте путь, права и блокировку файла.");
            } catch (IOException exception) {
                output.println("Ошибка чтения: " + exception.getMessage());
            }
        }
    }
}
