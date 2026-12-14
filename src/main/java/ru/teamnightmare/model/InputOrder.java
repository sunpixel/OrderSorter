package ru.teamnightmare.model;

import ru.teamnightmare.validation.OrderValidator;

/** Поля заказа из файла или ручной формы. ID, пакет и даты назначает БД. */
public record InputOrder(String orderNumber, String statusCode, long amountKopecks) {
    public InputOrder {
        OrderValidator.validateInputNumber(orderNumber);
        OrderValidator.validateStatus(statusCode);
        OrderValidator.validateAmount(amountKopecks);
    }
}
