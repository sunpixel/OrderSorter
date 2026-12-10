package ru.teamnightmare.db;

// ПРЕДЛОЖЕНИЕ: после согласования архитектуры перенести Builder в model.
// Сейчас пакет db отражает зависимость от JDBC-модели, а не структуру из задания.
public class OrderBuilder {

    private String orderNumber;
    // ПРЕДЛОЖЕНИЕ: решить, допустима ли сумма по умолчанию 0.
    // Сейчас отсутствие вызова amountKopecks(...) неотличимо от явно заданного нуля.
    // Ноль разрешён правилами приложения, поэтому само по себе это не ошибка.
    private long amountKopecks;
    private Long batchId;
    // ОГРАНИЧЕНИЕ: среди трёх предметных полей заказа есть статус, но Builder его не принимает.
    // Коннектор при сохранении выставит NEW. Для произвольного предметного Order
    // стоит добавить статус и согласовать его проверку через OrderValidator.

    public OrderBuilder orderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
        return this;
    }

    public OrderBuilder amountKopecks(long amountKopecks) {
        this.amountKopecks = amountKopecks;
        return this;
    }

    public OrderBuilder batchId(Long batchId) {
        this.batchId = batchId;
        return this;
    }

    public OrderData build() {

        // ОГРАНИЧЕНИЕ: номер обязателен до сохранения. Этот сценарий подходит ручному
        // вводу/файлу, но не автоматическому созданию, где номер сначала выдаёт БД.
        // ПРЕДЛОЖЕНИЕ: не подставлять фиктивный номер; для генерации использовать
        // GeneratedOrderData и createRandomBatch, а готовую модель собирать после выдачи ID.
        if (orderNumber == null || orderNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Номер заказа не может быть пустым"
            );
        }

        // ПРЕДЛОЖЕНИЕ: заменить дублирование правил вызовом общего OrderValidator.
        // Для ручного ввода нужен validateInputNumber, а не только проверка формата:
        // сейчас Builder принимает AUTO-1, но Database.createOrder его отклоняет.
        // Это подтверждённое расхождение контрактов, а не обход защиты базы.
        if (orderNumber.indexOf('\0') >= 0
                || orderNumber.codePointCount(0, orderNumber.length()) > 64
                || orderNumber.codePoints().anyMatch(
                c -> Character.isWhitespace(c)
                        || Character.isSpaceChar(c))) {
            throw new IllegalArgumentException(
                    "Номер заказа должен содержать от 1 до 64 символов без пробелов"
            );
        }

        // ПРЕДЛОЖЕНИЕ: использовать OrderValidator.validateAmount, чтобы правила
        // Builder, UI и коннектора не расходились при следующем изменении требований.
        if (amountKopecks < 0) {
            throw new IllegalArgumentException(
                    "Сумма заказа не может быть отрицательной"
            );
        }

        // Правильно: null означает отсутствие пакета, а заданный ID должен быть положительным.
        // ПРЕДЛОЖЕНИЕ: делегировать OrderValidator.validateBatchId.
        // Существование пакета проверяет FK SQLite, не Builder и не boolean-валидатор.
        if (batchId != null && batchId <= 0) {
            throw new IllegalArgumentException(
                    "ID пакета должен быть положительным"
            );
        }

        // ОГРАНИЧЕНИЕ: build() возвращает DTO OrderData, а не класс Order.
        // Это удобный объект параметров INSERT, но не заменяет Builder предметного
        // класса, который требуется заданием. Согласуйте этот контракт с автором модели.
        return new OrderData(
                orderNumber,
                amountKopecks,
                batchId
        );
    }

    /**
     * Данные нового заказа до сохранения в БД.
     */
    // ОГРАНИЧЕНИЕ: публичный конструктор record позволяет обойти build():
    // new OrderData("", -1, 0L) создаст объект без проверки.
    // Коннектор всё ещё отклоняет такие данные при сохранении.
    // ПРЕДЛОЖЕНИЕ: если DTO обязан всегда быть валидным, добавить компактный конструктор
    // с вызовами общего валидатора; если это намеренно непроверенный DTO — описать контракт.
    public record OrderData(
            String orderNumber,
            long amountKopecks,
            Long batchId
    ) {
    }
}
