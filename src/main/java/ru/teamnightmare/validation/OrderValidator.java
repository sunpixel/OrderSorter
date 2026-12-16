package ru.teamnightmare.validation;

import ru.teamnightmare.model.Order;

import java.util.List;

/** Чистые проверки правил приложения: без БД, ввода/вывода и изменения значений. */
public final class OrderValidator {
    public static final List<String> STATUS_CODES = List.of("NEW", "PAID", "SHIPPED", "DONE", "CANCELLED");
    public static final int MAX_BATCH_SIZE = 10_000;

    private OrderValidator() {
    }

    /** Управляющие и форматирующие символы опасны при выводе номера в терминал. */
    public static boolean isValidNumber(String number) {
        return number != null && !number.isBlank()
                && number.codePointCount(0, number.length()) <= 64
                && number.codePoints().noneMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c)
                        || Character.isISOControl(c) || Character.getType(c) == Character.FORMAT);
    }

    /** Номер из ручного ввода или файла не может занимать зарезервированный префикс. */
    public static boolean isValidInputNumber(String number) {
        return isValidNumber(number) && !number.startsWith("AUTO-");
    }

    public static boolean isValidStatus(String status) {
        return status != null && STATUS_CODES.contains(status);
    }

    public static boolean isValidAmount(Long amountKopecks) {
        return amountKopecks != null && amountKopecks >= 0;
    }

    /** Отсутствие пакета допустимо. Существование ID проверяет внешний ключ БД. */
    public static boolean isValidBatchId(Long batchId) {
        return batchId == null || isValidId(batchId);
    }

    public static boolean isValidId(Long id) {
        return id != null && id > 0;
    }

    public static boolean isValidCount(Integer count) {
        return count != null && count >= 1 && count <= MAX_BATCH_SIZE;
    }

    public static boolean isValidRange(Long minimum, Long maximum) {
        return isValidAmount(minimum) && isValidAmount(maximum) && maximum >= minimum;
    }

    public static boolean isValidGenerationParameters(Integer count, Long minimum, Long maximum) {
        return isValidCount(count) && isValidRange(minimum, maximum);
    }

    public static boolean isValidPage(Integer limit, Integer offset) {
        return limit != null && limit >= 1 && limit <= 1000 && offset != null && offset >= 0;
    }

    /** Три предметных поля и необязательная связь с пакетом до сохранения. */
    public static boolean isValidInputOrder(String number, String status, Long amountKopecks, Long batchId) {
        return isValidInputNumber(number) && isValidStatus(status)
                && isValidAmount(amountKopecks) && isValidBatchId(batchId);
    }

    /** Сохранённый заказ: AUTO-номер допустим; ID и даты обязательны. */
    public static boolean isValidOrder(Order order) {
        return order != null && isValidId(order.orderId()) && isValidNumber(order.orderNumber())
                && isValidStatus(order.statusCode()) && isValidAmount(order.amountKopecks())
                && isValidBatchId(order.batchId()) && order.createdAt() != null && order.updatedAt() != null
                && !order.updatedAt().isBefore(order.createdAt());
    }

    /** Строка суммы: только цифры 0–9, без знака, пробелов, дробной части и переполнения long. */
    public static boolean isValidAmountText(String text) {
        return isUnsignedLongText(text);
    }

    public static boolean isValidCountText(String text) {
        return isUnsignedLongText(text) && Long.parseLong(text) >= 1
                && Long.parseLong(text) <= MAX_BATCH_SIZE;
    }

    private static boolean isUnsignedLongText(String text) {
        if (text == null || text.isEmpty() || !text.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return false;
        }
        try {
            Long.parseLong(text);
            return true;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    // Совместимый API для слоя сохранения: те же правила, но с диагностикой на русском.
    public static void validateNumber(String number) {
        require(isValidNumber(number), "Номер заказа: от 1 до 64 символов без пробельных, управляющих и форматирующих символов");
    }

    public static void validateInputNumber(String number) {
        validateNumber(number);
        require(isValidInputNumber(number), "Префикс AUTO- зарезервирован для автоматических заказов");
    }

    public static void validateStatus(String status) {
        require(isValidStatus(status), "Неизвестный код статуса заказа");
    }

    public static void validateAmount(long amountKopecks) {
        require(isValidAmount(amountKopecks), "Сумма в копейках не может быть отрицательной");
    }

    public static void validateBatchId(Long batchId) {
        require(isValidBatchId(batchId), "ID пакета должен быть положительным");
    }

    public static void validateCount(int count) {
        require(isValidCount(count), "Количество заказов: от 1 до " + MAX_BATCH_SIZE);
    }

    public static void validateRange(long minimum, long maximum) {
        validateAmount(minimum);
        require(isValidRange(minimum, maximum), "Максимальная сумма не должна быть меньше минимальной");
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }
}
