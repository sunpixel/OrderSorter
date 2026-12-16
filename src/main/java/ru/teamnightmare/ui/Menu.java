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

/** Подготовка операции с навигацией; побочные эффекты разрешены только после подтверждения. */
public final class Menu {
    private final ConsoleInput input;
    private final PrintWriter output;
    private final SourceMenu sources;
    public Menu(Database database, BufferedReader reader, PrintWriter output) {
        this.output = output;
        this.input = new ConsoleInput(reader, output);
        this.sources = new SourceMenu(database, input, output);
    }
    private record Plan(SourceMenu.PreparedSource source, SortStrategy strategy, int mode,
                        int direction, Comparator<Order> comparator, String criterion,
                        ValueFilterMenu.Filter filter) { }

    public void run() throws IOException {
        while (true) {
            try {
                var plan = input.wizard(this::configure);
                if (plan == null) return;
                var loaded = plan.source().load();
                if (loaded.isEmpty()) continue;
                var orders = new CustomOrderList();
                loaded.forEach(orders::add);
                output.println("Загружено: " + orders.size() + ". Изменение порядка выполняется в памяти, не в таблице orders.");
                SortStrategy strategy = plan.strategy();
                int mode = plan.mode();
                orders = plan.filter().apply(orders);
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
                strategy.sort(orders, plan.comparator());
                output.println("Сортировка по " + plan.criterion() + (plan.direction() == 1 ? ", по возрастанию." : ", по убыванию."));
                if (mode == 2) output.println("Упорядочена только подпоследовательность чётных сумм. Нечётные на исходных местах; весь список может быть неупорядочен.");
                else output.println("Весь показанный список упорядочен.");
                for (var order : orders) output.printf("ID: %d; номер: %s; статус: %s; сумма: %s%n",
                        order.orderId(), safeText(order.orderNumber()), safeText(order.statusCode()), Money.format(order.amountKopecks()));
                output.flush();
            } catch (ConsoleInput.Cancelled exception) {
                output.println("Операция отменена. Возврат в главное меню; новые заказы не сохранены.");
                output.flush();
            } catch (ConsoleInput.Exit exception) {
                output.println("Выход. Незавершённая операция не сохранена.");
                output.flush();
                return;
            } catch (EOFException exception) {
                output.println("\nВвод завершён. Незавершённая операция не сохранена. Выход.");
                output.flush();
                return;
            } catch (ConsoleInput.ReadFailure exception) {
                throw exception;
            } catch (IllegalArgumentException | IllegalStateException exception) {
                output.println("Ошибка ввода: " + safeText(exception.getMessage()));
            } catch (SQLException exception) {
                output.println("Ошибка SQLite. Код: " + exception.getErrorCode() + ". Проверьте путь, права и блокировку файла.");
            } catch (IOException exception) {
                output.println("Ошибка чтения: " + safeText(exception.getMessage()));
            }
        }
    }

    private Plan configure() throws IOException, SQLException {
        output.println("\nИсточники: 1 — файл; 2 — БД; 3 — случайная генерация; 4 — ручная форма; 0 — выход");
        output.println("Навигация в любом запросе: /back — предыдущий ответ; /menu — отмена; /exit — выход.");
        int source = input.choice("Источник: ", 0, 4);
        if (source == 0) return null;
        var prepared = sources.prepare(source);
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
        var filter = new ValueFilterMenu(input, output).prepare();
        output.println("Параметры: источник — " + prepared.description() + "; заказов — " + prepared.count()
                + "; режим — " + mode + "; сортировка по " + criterion
                + (direction == 1 ? ", по возрастанию." : ", по убыванию."));
        if (prepared.savesOrders()) {
            output.println("Будет сохранён весь пакет из " + prepared.count()
                    + " новых заказов. Отбор и сортировка изменяют только показанный список.");
            if (input.choice("Подтвердить сохранение: 1 — сохранить и выполнить; 0 — отменить: ", 0, 1) == 0) {
                throw new ConsoleInput.Cancelled();
            }
        }
        return new Plan(prepared, strategy, mode, direction, comparator, criterion, filter);
    }

    /** Экранирует также старые записи БД и сообщения исключений, минующие новую валидацию. */
    private static String safeText(String text) {
        if (text == null) return "";
        var safe = new StringBuilder();
        text.codePoints().forEach(point -> {
            if (Character.isISOControl(point) || Character.getType(point) == Character.FORMAT) {
                safe.append(String.format("\\u%04X", point));
            } else safe.appendCodePoint(point);
        });
        return safe.toString();
    }
}
