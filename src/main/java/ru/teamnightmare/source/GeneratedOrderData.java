package ru.teamnightmare.source;

import ru.teamnightmare.validation.OrderValidator;

/** Проверенные значения до выдачи номера и сохранения в БД. Не является моделью заказа. */
public record GeneratedOrderData(String statusCode, long amountKopecks) {
    public GeneratedOrderData {
        OrderValidator.validateStatus(statusCode);
        OrderValidator.validateAmount(amountKopecks);
    }
}
