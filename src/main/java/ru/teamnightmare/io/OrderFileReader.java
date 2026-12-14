package ru.teamnightmare.io;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.csv.CSVFormat;
import ru.teamnightmare.model.InputOrder;
import ru.teamnightmare.validation.OrderValidator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Строгие форматы UTF-8: TXT (табуляция), CSV (запятая), JSON (массив объектов). */
public final class OrderFileReader {
    private static final String[] HEADER = {"orderNumber", "statusCode", "amountKopecks"};
    private static final Set<String> FIELDS = Set.of(HEADER);
    private static final long MAX_BYTES = 8 * 1024 * 1024;
    private final ObjectMapper mapper = new ObjectMapper(JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());

    public List<InputOrder> read(Path path) throws IOException {
        // Ограничиваем реально прочитанные байты, а не только Files.size(): файл может расти.
        byte[] bytes;
        try (var input = Files.newInputStream(path)) { bytes = input.readNBytes((int) MAX_BYTES + 1); }
        if (bytes.length > MAX_BYTES) throw new IOException("Файл превышает 8 МиБ");
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        } catch (java.nio.charset.CharacterCodingException e) { throw new IOException("Файл должен быть в UTF-8", e); }
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        try {
            List<InputOrder> values;
            if (name.endsWith(".json")) values = json(text);
            else if (name.endsWith(".csv")) values = delimited(text, ',');
            else if (name.endsWith(".txt")) values = delimited(text, '\t');
            else throw new IllegalArgumentException("Поддерживаются только TXT, CSV и JSON");
            OrderValidator.validateCount(values.size());
            return List.copyOf(values);
        } catch (java.io.UncheckedIOException e) {
            // Итератор Commons CSV оборачивает синтаксические ошибки в unchecked-исключение.
            throw new IOException("Некорректная структура CSV/TXT", e.getCause());
        } catch (IllegalArgumentException e) { throw new IOException("Некорректный файл: " + e.getMessage(), e); }
    }

    private List<InputOrder> delimited(String text, char delimiter) throws IOException {
        var format = CSVFormat.RFC4180.builder().setDelimiter(delimiter)
                .setHeader().setSkipHeaderRecord(true).setIgnoreEmptyLines(false).get();
        List<InputOrder> values = new ArrayList<>();
        try (var parser = format.parse(new java.io.StringReader(text))) {
            if (!parser.getHeaderNames().equals(List.of(HEADER))) {
                throw new IllegalArgumentException("Ожидается заголовок orderNumber, statusCode, amountKopecks в указанном порядке");
            }
            for (var record : parser) {
                if (record.size() != 3 || !OrderValidator.isValidAmountText(record.get(2))) {
                    throw new IllegalArgumentException("Строка " + record.getRecordNumber() + ": нужны три поля и целая неотрицательная сумма");
                }
                values.add(new InputOrder(record.get(0), record.get(1), Long.parseLong(record.get(2))));
                checkSize(values);
            }
        }
        return values;
    }

    private List<InputOrder> json(String text) throws IOException {
        JsonNode root;
        try (var parser = mapper.createParser(text)) {
            root = mapper.readTree(parser);
            if (parser.nextToken() != null) throw new IllegalArgumentException("После JSON-массива обнаружены лишние данные");
        }
        if (root == null || !root.isArray()) throw new IllegalArgumentException("JSON должен содержать массив заказов");
        List<InputOrder> values = new ArrayList<>();
        for (var node : root) {
            if (!node.isObject() || node.size() != 3) throw new IllegalArgumentException("В заказе должны быть ровно три поля");
            var names = node.fieldNames();
            while (names.hasNext()) if (!FIELDS.contains(names.next())) throw new IllegalArgumentException("Неизвестное поле JSON");
            if (!node.path("orderNumber").isTextual() || !node.path("statusCode").isTextual()
                    || !node.path("amountKopecks").isIntegralNumber() || !node.path("amountKopecks").canConvertToLong()) {
                throw new IllegalArgumentException("Типы полей JSON: строка, строка, целое число long");
            }
            values.add(new InputOrder(node.get("orderNumber").textValue(), node.get("statusCode").textValue(), node.get("amountKopecks").longValue()));
            checkSize(values);
        }
        return values;
    }

    private static void checkSize(List<InputOrder> values) {
        if (values.size() > OrderValidator.MAX_BATCH_SIZE) throw new IllegalArgumentException("Слишком много заказов");
    }
}
