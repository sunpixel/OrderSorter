package ru.teamnightmare.validation;

import org.junit.jupiter.api.Test;
import ru.teamnightmare.source.GeneratedOrderData;

import static org.junit.jupiter.api.Assertions.*;

class OrderValidatorTest {
    @Test
    void booleanChecksReturnFalseForInvalidValuesWithoutExceptions() {
        for (String number : new String[]{null, "", " ", "A B", "A\0B", "x".repeat(65)}) {
            assertFalse(OrderValidator.isValidNumber(number));
        }
        assertTrue(OrderValidator.isValidNumber("😀".repeat(64)));
        assertTrue(OrderValidator.isValidNumber("AUTO-000000000001"));
        assertFalse(OrderValidator.isValidInputNumber("AUTO-000000000001"));
        assertTrue(OrderValidator.isValidInputNumber("Заказ-1"));
        assertFalse(OrderValidator.isValidStatus(null));
        assertFalse(OrderValidator.isValidStatus("new"));
        OrderValidator.STATUS_CODES.forEach(status -> assertTrue(OrderValidator.isValidStatus(status)));
        assertTrue(OrderValidator.isValidAmount(0L));
        assertTrue(OrderValidator.isValidAmount(Long.MAX_VALUE));
        assertFalse(OrderValidator.isValidAmount(null));
        assertFalse(OrderValidator.isValidAmount(-1L));
        assertTrue(OrderValidator.isValidBatchId(null));
        assertTrue(OrderValidator.isValidBatchId(1L));
        assertFalse(OrderValidator.isValidBatchId(0L));
        assertFalse(OrderValidator.isValidId(null));
        assertFalse(OrderValidator.isValidId(-1L));
    }

    @Test
    void validatesGenerationAndPagesAsBoolean() {
        assertTrue(OrderValidator.isValidGenerationParameters(1, 0L, Long.MAX_VALUE));
        assertTrue(OrderValidator.isValidGenerationParameters(10000, 5L, 5L));
        assertFalse(OrderValidator.isValidGenerationParameters(null, 0L, 1L));
        assertFalse(OrderValidator.isValidGenerationParameters(0, 0L, 1L));
        assertFalse(OrderValidator.isValidGenerationParameters(10001, 0L, 1L));
        assertFalse(OrderValidator.isValidRange(null, 1L));
        assertFalse(OrderValidator.isValidRange(0L, null));
        assertFalse(OrderValidator.isValidRange(-1L, 1L));
        assertFalse(OrderValidator.isValidRange(2L, 1L));
        assertTrue(OrderValidator.isValidPage(1, 0));
        assertTrue(OrderValidator.isValidPage(1000, Integer.MAX_VALUE));
        assertFalse(OrderValidator.isValidPage(null, 0));
        assertFalse(OrderValidator.isValidPage(1, null));
        assertFalse(OrderValidator.isValidPage(1001, 0));
        assertFalse(OrderValidator.isValidPage(0, 0));
        assertFalse(OrderValidator.isValidPage(10, -1));
    }

    @Test
    void validatesRawNumericInputWithoutThrowing() {
        for (String text : new String[]{null, "", " ", "-1", "+1", "1.0", "1,00", " 1", "1 ", "١", "1e3",
                "9223372036854775808"}) {
            assertFalse(OrderValidator.isValidAmountText(text));
            assertFalse(OrderValidator.isValidCountText(text));
        }
        assertTrue(OrderValidator.isValidAmountText("0"));
        assertTrue(OrderValidator.isValidAmountText("0001"));
        assertTrue(OrderValidator.isValidAmountText(Long.toString(Long.MAX_VALUE)));
        assertFalse(OrderValidator.isValidCountText("0"));
        assertFalse(OrderValidator.isValidCountText("10001"));
        assertTrue(OrderValidator.isValidCountText("1"));
        assertTrue(OrderValidator.isValidCountText("10000"));
    }

    @Test
    void validatesWholeInputAndPersistedOrder() {
        assertTrue(OrderValidator.isValidInputOrder("ORD-1", "NEW", 0L, null));
        assertFalse(OrderValidator.isValidInputOrder("AUTO-1", "NEW", 0L, null));
        assertFalse(OrderValidator.isValidInputOrder("ORD-1", null, 0L, null));
        assertFalse(OrderValidator.isValidInputOrder("ORD-1", "NEW", null, null));
        assertFalse(OrderValidator.isValidInputOrder("ORD-1", "NEW", 0L, -1L));
        var now = java.time.OffsetDateTime.parse("2026-12-10T12:00:00Z");
        assertTrue(OrderValidator.isValidOrder(new ru.teamnightmare.model.Order(
                1, "AUTO-1", "NEW", 0, null, now, now)));
        assertFalse(OrderValidator.isValidOrder(null));
        assertFalse(OrderValidator.isValidOrder(new ru.teamnightmare.model.Order(
                0, "ORD-1", "NEW", 0, null, now, now)));
        assertFalse(OrderValidator.isValidOrder(new ru.teamnightmare.model.Order(
                1, "ORD-1", "NEW", 0, null, null, now)));
        assertFalse(OrderValidator.isValidOrder(new ru.teamnightmare.model.Order(
                1, "ORD-1", "NEW", 0, null, now, null)));
        assertFalse(OrderValidator.isValidOrder(new ru.teamnightmare.model.Order(
                1, "ORD-1", "NEW", 0, null, now, now.minusSeconds(1))));
    }

    @Test
    void validatesUnicodeNumbersWithoutChangingThem() {
        assertDoesNotThrow(() -> OrderValidator.validateNumber("Заказ-'😀"));
        assertDoesNotThrow(() -> OrderValidator.validateNumber("😀".repeat(64)));
        for (String number : new String[]{null, "", "A B", "A\tB", "A\nB", "A\0B", "A B", "😀".repeat(65)}) {
            assertThrows(IllegalArgumentException.class, () -> OrderValidator.validateNumber(number));
        }
        for (int whitespace : new int[]{0x1680, 0x2007, 0x2028, 0x202f, 0x3000}) {
            assertThrows(IllegalArgumentException.class,
                    () -> OrderValidator.validateNumber("A" + Character.toString(whitespace) + "B"));
        }
        assertDoesNotThrow(() -> OrderValidator.validateNumber("AUTO-000000000001"));
        assertThrows(IllegalArgumentException.class,
                () -> OrderValidator.validateInputNumber("AUTO-000000000001"));
    }

    @Test
    void validatesAllFieldsAndGenerationBounds() {
        for (String status : OrderValidator.STATUS_CODES) {
            assertDoesNotThrow(() -> new GeneratedOrderData(status, 0));
        }
        assertThrows(IllegalArgumentException.class, () -> new GeneratedOrderData(null, 0));
        assertThrows(IllegalArgumentException.class, () -> new GeneratedOrderData("new", 0));
        assertThrows(IllegalArgumentException.class, () -> new GeneratedOrderData("NEW", -1));
        assertDoesNotThrow(() -> OrderValidator.validateBatchId(null));
        assertDoesNotThrow(() -> OrderValidator.validateBatchId(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> OrderValidator.validateBatchId(0L));
        assertThrows(IllegalArgumentException.class, () -> OrderValidator.validateBatchId(-1L));
        assertDoesNotThrow(() -> OrderValidator.validateCount(1));
        assertDoesNotThrow(() -> OrderValidator.validateCount(10000));
        assertThrows(IllegalArgumentException.class, () -> OrderValidator.validateCount(10001));
        assertDoesNotThrow(() -> OrderValidator.validateRange(0, Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> OrderValidator.validateRange(1, 0));
    }
}
