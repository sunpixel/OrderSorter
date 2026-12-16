package ru.teamnightmare.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class ImportSafetyTest {
    @TempDir Path directory;
    private final OrderFileReader reader = new OrderFileReader();

    @Test void rejectsOversizedFilesBeforeParsing() throws Exception {
        Path path = directory.resolve("oversized.json");
        try (var output = Files.newOutputStream(path)) {
            byte[] block = new byte[8192];
            for (int i = 0; i < 1024; i++) output.write(block);
            output.write(0);
        }
        IOException error = assertThrows(IOException.class, () -> reader.read(path));
        assertTrue(error.getMessage().contains("8 МиБ"));
    }

    @Test void rejectsMoreThanTenThousandOrders() throws Exception {
        Path path = Files.writeString(directory.resolve("too-many.csv"),
                "orderNumber,statusCode,amountKopecks\n" + "A,NEW,1\n".repeat(10_001));
        assertThrows(IOException.class, () -> reader.read(path));
    }

    @Test void rejectsTerminalAndFormattingControlsAcrossAllFormats() throws Exception {
        for (int code : new int[]{1, 7, 8, 27, 127, 0x9B, 0x202E, 0x200B}) {
            String number = "A" + Character.toString(code) + "B";
            for (String extension : new String[]{"csv", "txt", "json"}) {
                String text = switch (extension) {
                    case "csv" -> "orderNumber,statusCode,amountKopecks\n" + number + ",NEW,1\n";
                    case "txt" -> "orderNumber\tstatusCode\tamountKopecks\n" + number + "\tNEW\t1\n";
                    default -> "[{\"orderNumber\":\"A" + String.format("\\u%04x", code)
                            + "B\",\"statusCode\":\"NEW\",\"amountKopecks\":1}]";
                };
                Path path = Files.writeString(directory.resolve("control." + extension), text);
                assertThrows(IOException.class, () -> reader.read(path), extension + ":" + code);
            }
        }
    }
}
