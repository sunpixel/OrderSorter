package ru.teamnightmare.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;

class OrderFileReaderTest {
    @TempDir Path directory;
    private final OrderFileReader reader = new OrderFileReader();
    private Path file(String extension, String text) throws IOException {
        return Files.writeString(directory.resolve("orders." + extension), text);
    }
    @Test void readsThreeFormats() throws IOException {
        var csv = reader.read(file("csv", "orderNumber,statusCode,amountKopecks\r\n\"ЗАКАЗ,1\",PAID,42\r\n"));
        assertEquals("ЗАКАЗ,1", csv.getFirst().orderNumber());
        assertEquals(42, csv.getFirst().amountKopecks());
        var txt = reader.read(file("txt", "orderNumber\tstatusCode\tamountKopecks\nН-1\tNEW\t0\n"));
        assertEquals(0, txt.getFirst().amountKopecks());
        var json = reader.read(file("json", "[{\"orderNumber\":\"Я-1\",\"statusCode\":\"DONE\",\"amountKopecks\":9223372036854775807}]"));
        assertEquals(Long.MAX_VALUE, json.getFirst().amountKopecks());
    }
    @Test void rejectsInvalidJsonTypesAndStructure() throws IOException {
        for (String amount : new String[]{"\"42\"", "4.2", "null", "9223372036854775808", "-1", "true"}) {
            var path = file("json", "[{\"orderNumber\":\"X\",\"statusCode\":\"NEW\",\"amountKopecks\":" + amount + "}]");
            assertThrows(IOException.class, () -> reader.read(path), amount);
        }
        for (String text : new String[]{"[]", "{}", "null", "[] []",
                "[{\"orderNumber\":\"X\",\"orderNumber\":\"Y\",\"statusCode\":\"NEW\",\"amountKopecks\":1}]",
                "[{\"orderNumber\":\"X\",\"statusCode\":\"NEW\",\"amountKopecks\":1,\"extra\":0}]"}) {
            var path = file("json", text);
            assertThrows(IOException.class, () -> reader.read(path), text);
        }
    }
    @Test void rejectsInvalidDelimitedData() throws IOException {
        for (String text : new String[]{"number,status,amount\nX,NEW,1", "orderNumber,statusCode,amountKopecks\nX,NEW,1,2",
                "orderNumber,statusCode,amountKopecks\nAUTO-1,NEW,1", "orderNumber,statusCode,amountKopecks\nX,BAD,1",
                "orderNumber,statusCode,amountKopecks\nX,NEW,9223372036854775808"}) {
            var path = file("csv", text);
            assertThrows(IOException.class, () -> reader.read(path), text);
        }
    }
    @Test void rejectsUnclosedCsvQuote() throws IOException {
        var path = file("csv", "orderNumber,statusCode,amountKopecks\n\"unclosed,NEW,1");
        assertThrows(IOException.class, () -> reader.read(path));
    }
    @Test void rejectsMalformedUtf8() throws IOException {
        Path path = directory.resolve("bad.txt");
        Files.write(path, new byte[]{(byte) 0xc3, 0x28});
        assertThrows(IOException.class, () -> reader.read(path));
    }
}
