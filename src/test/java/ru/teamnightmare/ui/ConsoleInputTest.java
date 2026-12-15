package ru.teamnightmare.ui;

import org.junit.jupiter.api.Test;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;

class ConsoleInputTest {
    @Test void retriesInvalidInputAndHandlesEof() throws IOException {
        var output = new StringWriter();
        var input = new ConsoleInput(new BufferedReader(new StringReader("abc\n9223372036854775808\n0\n3\n")), new PrintWriter(output));
        assertEquals(3, input.choice("Выбор: ", 1, 4));
        assertTrue(output.toString().contains("Введите целое число"));
        assertThrows(EOFException.class, () -> input.text("Далее: "));
    }
    @Test void acceptsMaximumAmount() throws IOException {
        var input = new ConsoleInput(new BufferedReader(new StringReader("-1\n9223372036854775807\n92233720368547758,07\n")), new PrintWriter(new StringWriter()));
        assertEquals(Long.MAX_VALUE, input.amount("Сумма: "));
    }
}
