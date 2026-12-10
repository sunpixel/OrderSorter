package ru.teamnightmare.db;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Перенесён из feature/sqlite-integration (898a327), логика тестов сохранена.
// ПРЕДЛОЖЕНИЕ: дополнить случаи null, пробельных символов, NUL, 64/65 символов,
// кириллицы и supplementary Unicode-символов. 64 emoji — это 64 code point, не 64 char.
class OrderBuilderTest {

    @Test
    void shouldBuildValidOrder() {

        OrderBuilder.OrderData order = new OrderBuilder()
                .orderNumber("ORDER-001")
                .amountKopecks(150000L)
                .batchId(null)
                .build();

        assertEquals("ORDER-001", order.orderNumber());
        assertEquals(150000L, order.amountKopecks());
        assertNull(order.batchId());
        // ПРЕДЛОЖЕНИЕ: отдельные положительные тесты для 0 и Long.MAX_VALUE,
        // а также положительного batchId. Статус проверить после добавления его в контракт.
    }

    @Test
    void shouldRejectEmptyOrderNumber() {

        assertThrows(IllegalArgumentException.class, () ->
                new OrderBuilder()
                        .orderNumber("")
                        .amountKopecks(1000L)
                        .build()
        );
        // ПРЕДЛОЖЕНИЕ: отдельно проверить отсутствие вызова orderNumber и строку из пробелов.
    }

    @Test
    void shouldRejectNegativeAmount() {

        assertThrows(IllegalArgumentException.class, () ->
                new OrderBuilder()
                        .orderNumber("ORDER-002")
                        .amountKopecks(-100L)
                        .build()
        );
    }

    @Test
    void shouldRejectInvalidBatchId() {

        assertThrows(IllegalArgumentException.class, () ->
                new OrderBuilder()
                        .orderNumber("ORDER-003")
                        .amountKopecks(1000L)
                        .batchId(0L)
                        .build()
        );
        // ПРЕДЛОЖЕНИЕ: проверить также отрицательный ID. Несуществующий положительный
        // ID — уже сценарий интеграционного теста FK, а не обязанность Builder.
    }

    // ПРЕДЛОЖЕНИЕ: после согласования поведения добавить проверки AUTO-префикса
    // и прямого создания OrderData. Пока Builder принимает AUTO-номер, а публичный
    // конструктор DTO не проверяет поля. Не стоит закреплять это как желательное поведение.
}
