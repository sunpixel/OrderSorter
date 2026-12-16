package ru.teamnightmare.ui;

import ru.teamnightmare.collection.CustomOrderList;
import ru.teamnightmare.model.Order;
import ru.teamnightmare.validation.OrderValidator;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.function.ToIntFunction;

/** Отбор по значению внутри загруженной выборки, без изменения БД. */
public final class ValueFilterMenu {
    private final ConsoleInput input;
    private final PrintWriter output;

    public ValueFilterMenu(ConsoleInput input, PrintWriter output) {
        this.input = input;
        this.output = output;
    }

    @FunctionalInterface
    public interface Filter { CustomOrderList apply(CustomOrderList orders); }

    public CustomOrderList apply(CustomOrderList orders) throws IOException {
        return prepare().apply(orders);
    }

    /** Только ввод параметров: подготовленный фильтр применяется после подтверждения операции. */
    public Filter prepare() throws IOException {
        int condition = input.choice("Отбор: 1 — без условия; 2 — равно значению; 3 — от значения включительно; 4 — до значения включительно; 5 — диапазон включительно: ", 1, 5);
        if (condition == 1) {
            output.println("Условие: без отбора.");
            return orders -> orders;
        }
        int field = input.choice("Поле отбора: 1 — номер заказа; 2 — статус; 3 — сумма: ", 1, 3);
        output.println("Условие применяется только к загруженным заказам. Из БД ничего не удаляется.");
        if (field == 1) output.println("Номера сравниваются лексикографически, с учётом регистра (N-100 перед N-20).");
        if (field == 2) output.println("Порядок статусов: " + OrderValidator.STATUS_CODES);
        ToIntFunction<Order> lower;
        ToIntFunction<Order> upper = null;
        String description;
        if (field == 3) {
            long first = input.amount(condition == 5 ? "Нижняя граница, руб.: " : "Значение, руб.: ");
            lower = order -> Long.compare(order.amountKopecks(), first);
            description = Money.format(first);
            if (condition == 5) {
                long last = Money.parseRubles(input.validated("Верхняя граница, руб.: ",
                        value -> Money.isValidRubles(value) && Money.parseRubles(value) >= first,
                        "Введите корректную сумму; верхняя граница не должна быть меньше нижней"));
                final long end = last;
                upper = order -> Long.compare(order.amountKopecks(), end);
                description += " — " + Money.format(last);
            }
        } else {
            String first = readValue(field, condition == 5 ? "Нижняя граница: " : "Значение: ");
            lower = order -> compare(field, value(order, field), first);
            description = first;
            if (condition == 5) {
                String last = input.validated("Верхняя граница: ",
                        value -> (field == 1 ? OrderValidator.isValidNumber(value) : OrderValidator.isValidStatus(value))
                                && compare(field, value, first) >= 0,
                        "Введите корректное значение; верхняя граница не должна быть меньше нижней");
                final String end = last;
                upper = order -> compare(field, value(order, field), end);
                description += " — " + last;
            }
        }
        final ToIntFunction<Order> upperBound = upper;
        String operation = switch (condition) {
            case 2 -> "равно";
            case 3 -> "от (включительно)";
            case 4 -> "до (включительно)";
            default -> "диапазон (включительно)";
        };
        String fieldName = switch (field) { case 1 -> "номер заказа"; case 2 -> "статус"; default -> "сумма"; };
        output.println("Условие: " + fieldName + ", " + operation + " " + description);
        return orders -> {
            var selected = new CustomOrderList();
            for (var order : orders) {
                int comparison = lower.applyAsInt(order);
                boolean matches = switch (condition) {
                    case 2 -> comparison == 0;
                    case 3 -> comparison >= 0;
                    case 4 -> comparison <= 0;
                    case 5 -> comparison >= 0 && upperBound.applyAsInt(order) <= 0;
                    default -> throw new IllegalStateException("Неизвестное условие отбора");
                };
                if (matches) selected.add(order);
            }
            output.println("После отбора: " + selected.size() + " из " + orders.size());
            return selected;
        };
    }

    private String readValue(int field, String prompt) throws IOException {
        return input.validated(prompt, field == 1 ? OrderValidator::isValidNumber : OrderValidator::isValidStatus,
                field == 1 ? "Нужен номер из 1–64 символов без пробелов" : "Выберите статус из " + OrderValidator.STATUS_CODES);
    }

    private static String value(Order order, int field) {
        return field == 1 ? order.orderNumber() : order.statusCode();
    }

    private static int compare(int field, String first, String second) {
        return field == 1 ? first.compareTo(second)
                : Integer.compare(OrderValidator.STATUS_CODES.indexOf(first), OrderValidator.STATUS_CODES.indexOf(second));
    }
}
