package ru.teamnightmare.ui;

import java.math.BigDecimal;

/** Перевод рублей интерфейса в целые копейки без double и округления. */
public final class Money {
    private Money() { }

    public static long parseRubles(String text) {
        if (text == null || !text.matches("[0-9]+([.,][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Введите рубли, например 123,45 (не более двух знаков после запятой)");
        }
        try {
            return new BigDecimal(text.replace(',', '.')).movePointRight(2).longValueExact();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Сумма превышает 92233720368547758,07 руб.", exception);
        }
    }

    public static boolean isValidRubles(String text) {
        try { parseRubles(text); return true; }
        catch (IllegalArgumentException exception) { return false; }
    }

    public static String format(long kopecks) {
        if (kopecks < 0) throw new IllegalArgumentException("Сумма не может быть отрицательной");
        long remainder = kopecks % 100;
        return kopecks / 100 + " руб. " + (remainder < 10 ? "0" : "") + remainder + " коп.";
    }
}
