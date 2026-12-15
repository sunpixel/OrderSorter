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
                if (loaded.isEmpty()) continue;
                var orders = new CustomOrderList();
                loaded.stream().forEachOrdered(orders::add);
                output.println("Загружено: " + orders.size() + ". Изменение порядка выполняется в памяти, не в таблице orders.");
                output.println("Поле определяет, что сравнивать; направление — в каком порядке; алгоритм — как выполнять сортировку.");
                output.println("Алгоритмы: 1 — пузырьком; 2 — вставками; 3 — выбором; 4 — чётно-нечётный (это не фильтр сумм)");
                SortStrategy strategy = switch (input.choice("Алгоритм: ", 1, 4)) {
                    case 1 -> new BubbleSort();
                    case 2 -> new InsertionSort();
                    case 3 -> new SelectionSort();
                    default -> new EvenOddSort();
                };
                output.println("Чётность проверяется по точной сумме в копейках, без округления рублей.");
                int mode = input.choice("Режим: 1 — сортировать все; 2 — сортировать чётные, оставив нечётные на местах; 3 — оставить только чётные: ", 1, 3);
                int field = input.choice("Сортировать по: 1 — номеру заказа; 2 — статусу; 3 — сумме: ", 1, 3);
                Comparator<Order> comparator = switch (field) {
                    case 1 -> new OrderNumberComparator();
                    case 2 -> new OrderStatusComparator();
                    default -> new OrderAmountKopecksComparator();
                };
                int direction = input.choice("Направление: 1 — по возрастанию; 2 — по убыванию: ", 1, 2);
                if (direction == 2) comparator = comparator.reversed();
                String criterion = switch (field) {
                    case 1 -> "номеру заказа (лексикографически)";
                    case 2 -> "статусу (NEW → PAID → SHIPPED → DONE → CANCELLED)";
                    default -> "сумме";
                };
                orders = new ValueFilterMenu(input, output).apply(orders);
                if (orders.size() == 0) {
                    output.println("По заданному условию заказов нет. Возврат в главное меню.");
                    continue;
                }
                if (mode == 2) {
                    strategy = new EvenValuesSort(strategy);
                } else if (mode == 3) {
                    var filtered = new CustomOrderList();
                    for (var order : orders) {
                        if (order.amountKopecks() % 2 == 0) filtered.add(order);
                    }
                    output.println("Оставлено чётных: " + filtered.size() + "; исключено нечётных: " + (orders.size() - filtered.size()));
                    orders = filtered;
                    if (orders.size() == 0) {
                        output.println("Заказов с чётной суммой нет. Показывать нечего. Возврат в главное меню.");
                        continue;
                    }
                }
                strategy.sort(orders, comparator);
                output.println("Сортировка по " + criterion + (direction == 1 ? ", по возрастанию." : ", по убыванию."));
                if (mode == 2) output.println("Упорядочена только подпоследовательность чётных сумм. Нечётные на исходных местах; весь список может быть неупорядочен.");
                else output.println("Весь показанный список упорядочен.");
                for (var order : orders) output.printf("ID: %d; номер: %s; статус: %s; сумма: %s%n",
                        order.orderId(), order.orderNumber(), order.statusCode(), Money.format(order.amountKopecks()));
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
