package ru.teamnightmare.db;

import ru.teamnightmare.model.Order;

import org.sqlite.SQLiteConfig;
import ru.teamnightmare.source.GeneratedOrderData;
import ru.teamnightmare.validation.OrderValidator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Простой JDBC-коннектор. Каждый метод открывает и закрывает собственное соединение. */
public final class Database {
    private static final String COLUMNS =
            "order_id, order_number, status_code, amount_kopecks, batch_id, created_at, updated_at";

    private final Path path;

    private Database(Path path) {
        this.path = path.toAbsolutePath().normalize();
        if (this.path.toString().contains("?") || this.path.toString().contains("#")) {
            throw new IllegalArgumentException("Путь к базе не должен содержать ? или #");
        }
    }

    /** Создаёт коннектор для файловой SQLite-базы, пока не открывая её. */
    public static Database at(Path path) {
        return new Database(java.util.Objects.requireNonNull(path, "Путь к базе обязателен"));
    }

    public static Database fromEnvironment() {
        return fromEnvironment(System.getenv());
    }

    static Database fromEnvironment(Map<String, String> environment) {
        String value = environment.getOrDefault("DB_PATH", "data/nightmare.db");
        if (value.isBlank()) {
            throw new IllegalArgumentException("DB_PATH не должен быть пустым");
        }
        return at(Path.of(value));
    }

    public Path path() {
        return path;
    }

    /** Вызывающий код обязан закрыть полученное соединение через try-with-resources. */
    public Connection openConnection() throws SQLException {
        try {
            Files.createDirectories(path.getParent());
        } catch (IOException exception) {
            throw new SQLException("Не удалось создать каталог базы данных", exception);
        }
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);
        return DriverManager.getConnection("jdbc:sqlite:" + path, config.toProperties());
    }

    /** Создаёт схему и справочники один раз. Повторный вызов сохраняет данные. */
    public void initialize() throws SQLException {
        try (Connection connection = openConnection();
             var statement = connection.createStatement()) {
            // Блокировка писателя до чтения версии защищает от одновременной инициализации.
            statement.execute("BEGIN IMMEDIATE");
            try {
                int version;
                try (var result = statement.executeQuery("PRAGMA user_version")) {
                    if (!result.next()) {
                        throw new SQLException("Не удалось прочитать версию схемы SQLite");
                    }
                    version = result.getInt(1);
                }
                if (version < 0 || version > 2) {
                    throw new SQLException("Неподдерживаемая версия схемы SQLite: " + version);
                }
                if (version == 0) {
                    statement.executeUpdate(readSchema("001_schema.sql"));
                    version = 1;
                }
                if (version == 1) {
                    statement.executeUpdate(readSchema("002_auto_numbers.sql"));
                }
                statement.execute("PRAGMA user_version = 2");
                statement.execute("COMMIT");
            } catch (SQLException | RuntimeException exception) {
                try {
                    statement.execute("ROLLBACK");
                } catch (SQLException rollbackError) {
                    exception.addSuppressed(rollbackError);
                }
                throw exception;
            }
        }
    }

    /** Создаёт заказ со статусом NEW; batchId может быть null. Возвращает строку из БД. */
    public Order createOrder(String orderNumber, long amountKopecks, Long batchId) throws SQLException {
        OrderValidator.validateInputNumber(orderNumber);
        OrderValidator.validateAmount(amountKopecks);
        OrderValidator.validateBatchId(batchId);
        String sql = "INSERT INTO orders (order_number, amount_kopecks, batch_id) VALUES (?, ?, ?) RETURNING " + COLUMNS;
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, orderNumber);
            statement.setLong(2, amountKopecks);
            if (batchId == null) {
                statement.setNull(3, Types.BIGINT);
            } else {
                statement.setLong(3, batchId);
            }
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("База не вернула созданный заказ");
                }
                return readOrder(result);
            }
        }
    }

    /** Пустой Optional означает, что заказа с таким ID нет. */
    public Optional<Order> findOrder(long orderId) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM orders WHERE order_id = ?";
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(readOrder(result)) : Optional.empty();
            }
        }
    }

    /** Читает страницу заказов в стабильном порядке, не загружая всю таблицу. */
    public List<Order> listOrders(int limit, int offset) throws SQLException {
        if (!OrderValidator.isValidPage(limit, offset)) {
            throw new IllegalArgumentException("Размер страницы: 1–1000; смещение: не меньше 0");
        }
        String sql = "SELECT " + COLUMNS + " FROM orders ORDER BY order_id LIMIT ? OFFSET ?";
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            statement.setInt(2, offset);
            try (ResultSet result = statement.executeQuery()) {
                List<Order> orders = new ArrayList<>();
                while (result.next()) {
                    orders.add(readOrder(result));
                }
                return List.copyOf(orders);
            }
        }
    }

    /** Возвращает false, если заказ не найден. Переходы между статусами здесь не ограничены. */
    public boolean updateOrderStatus(long orderId, String statusCode) throws SQLException {
        OrderValidator.validateStatus(statusCode);
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE orders SET status_code = ? WHERE order_id = ?")) {
            statement.setString(1, statusCode);
            statement.setLong(2, orderId);
            return statement.executeUpdate() == 1;
        }
    }

    /** Физически удаляет заказ и связанные sort_run_item согласно ON DELETE CASCADE. */
    public boolean deleteOrder(long orderId) throws SQLException {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM orders WHERE order_id = ?")) {
            statement.setLong(1, orderId);
            return statement.executeUpdate() == 1;
        }
    }

    /** Создаёт пакет RANDOM целиком; результат возвращается только после COMMIT. */
    public List<Order> createRandomBatch(List<GeneratedOrderData> values) throws SQLException {
        if (values == null) {
            throw new IllegalArgumentException("Данные пакета обязательны");
        }
        List<GeneratedOrderData> snapshot = List.copyOf(values);
        OrderValidator.validateCount(snapshot.size());
        try (Connection connection = openConnection(); var transaction = connection.createStatement()) {
            transaction.execute("BEGIN IMMEDIATE");
            try {
                long batchId;
                try (var statement = connection.prepareStatement(
                        "INSERT INTO import_batch(source_code, requested_count) VALUES ('RANDOM', ?) RETURNING batch_id")) {
                    statement.setInt(1, snapshot.size());
                    try (var result = statement.executeQuery()) {
                        if (!result.next()) {
                            throw new SQLException("БД не вернула ID пакета");
                        }
                        batchId = result.getLong(1);
                    }
                }
                List<Order> orders = new ArrayList<>(snapshot.size());
                for (GeneratedOrderData value : snapshot) {
                    orders.add(createAutomaticOrder(connection, batchId, value));
                }
                try (var statement = connection.prepareStatement(
                        "UPDATE import_batch SET loaded_count = ? WHERE batch_id = ?")) {
                    statement.setInt(1, orders.size());
                    statement.setLong(2, batchId);
                    statement.executeUpdate();
                }
                transaction.execute("COMMIT");
                return List.copyOf(orders);
            } catch (SQLException | RuntimeException exception) {
                try {
                    transaction.execute("ROLLBACK");
                } catch (SQLException rollbackError) {
                    exception.addSuppressed(rollbackError);
                }
                throw exception;
            }
        }
    }

    private static Order createAutomaticOrder(Connection connection, long batchId, GeneratedOrderData value)
            throws SQLException {
        String number;
        // Старые базы могли содержать AUTO-номера. Занятые значения пропускаются под блокировкой писателя.
        while (true) {
            try (var statement = connection.prepareStatement(
                    "UPDATE order_number_sequence SET last_value = last_value + 1 " +
                    "WHERE sequence_id = 1 AND last_value < 9223372036854775807 " +
                    "RETURNING 'AUTO-' || printf('%012d', last_value)")) {
                try (var result = statement.executeQuery()) {
                    if (!result.next()) {
                        throw new SQLException("Исчерпан диапазон автоматических номеров или отсутствует счётчик");
                    }
                    number = result.getString(1);
                }
            }
            try (var statement = connection.prepareStatement("SELECT 1 FROM orders WHERE order_number = ?")) {
                statement.setString(1, number);
                try (var result = statement.executeQuery()) {
                    if (!result.next()) {
                        break;
                    }
                }
            }
        }
        long id;
        try (var statement = connection.prepareStatement(
                "INSERT INTO orders(order_number, amount_kopecks, batch_id) VALUES (?, 0, ?) " +
                "RETURNING order_id, order_number")) {
            statement.setString(1, number);
            statement.setLong(2, batchId);
            try (var result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("БД не вернула созданный заказ");
                }
                id = result.getLong("order_id");
                number = result.getString("order_number");
            }
        }
        try (var statement = connection.prepareStatement(
                "UPDATE orders SET status_code = ?, amount_kopecks = ? WHERE order_id = ? AND order_number = ?")) {
            statement.setString(1, value.statusCode());
            statement.setLong(2, value.amountKopecks());
            statement.setLong(3, id);
            statement.setString(4, number);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Не удалось заполнить созданный заказ");
            }
        }
        // Читаем после UPDATE: RETURNING не включает изменения AFTER-триггера updated_at.
        try (var statement = connection.prepareStatement("SELECT " + COLUMNS + " FROM orders WHERE order_id = ?")) {
            statement.setLong(1, id);
            try (var result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("Созданный заказ не найден");
                }
                return readOrder(result);
            }
        }
    }

    /** Сохраняет проверенный пакет FILE/MANUAL целиком, включая исходные статусы. */
    public List<Order> createInputBatch(String source, String fileName,
                                       List<ru.teamnightmare.model.InputOrder> values) throws SQLException {
        if (!"FILE".equals(source) && !"MANUAL".equals(source)) {
            throw new IllegalArgumentException("Ожидается источник FILE или MANUAL");
        }
        if ("FILE".equals(source) && (fileName == null || fileName.isBlank())) {
            throw new IllegalArgumentException("Имя файла обязательно");
        }
        List<ru.teamnightmare.model.InputOrder> snapshot = List.copyOf(values);
        OrderValidator.validateCount(snapshot.size());
        try (Connection connection = openConnection(); var transaction = connection.createStatement()) {
            transaction.execute("BEGIN IMMEDIATE");
            try {
                long batchId;
                try (var statement = connection.prepareStatement(
                        "INSERT INTO import_batch(source_code, file_name, requested_count) VALUES (?, ?, ?) RETURNING batch_id")) {
                    statement.setString(1, source);
                    statement.setString(2, fileName);
                    statement.setInt(3, snapshot.size());
                    try (var result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("БД не вернула ID пакета");
                        batchId = result.getLong(1);
                    }
                }
                List<Order> orders = new ArrayList<>(snapshot.size());
                try (var statement = connection.prepareStatement(
                        "INSERT INTO orders(order_number, status_code, amount_kopecks, batch_id) VALUES (?, ?, ?, ?) RETURNING " + COLUMNS)) {
                    for (var value : snapshot) {
                        statement.setString(1, value.orderNumber());
                        statement.setString(2, value.statusCode());
                        statement.setLong(3, value.amountKopecks());
                        statement.setLong(4, batchId);
                        try (var result = statement.executeQuery()) {
                            if (!result.next()) throw new SQLException("БД не вернула заказ");
                            orders.add(readOrder(result));
                        }
                    }
                }
                try (var statement = connection.prepareStatement("UPDATE import_batch SET loaded_count = ? WHERE batch_id = ?")) {
                    statement.setInt(1, orders.size());
                    statement.setLong(2, batchId);
                    statement.executeUpdate();
                }
                transaction.execute("COMMIT");
                return List.copyOf(orders);
            } catch (SQLException | RuntimeException exception) {
                try { transaction.execute("ROLLBACK"); }
                catch (SQLException rollback) { exception.addSuppressed(rollback); }
                throw exception;
            }
        }
    }

    /** Количество сохранённых заказов; результат может измениться при работе других клиентов. */
    public long countOrders() throws SQLException {
        try (Connection connection = openConnection();
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT count(*) FROM orders")) {
            if (!result.next()) throw new SQLException("Не удалось получить количество заказов");
            return result.getLong(1);
        }
    }

    /** Читает выборку одним SELECT: согласованный снимок даже при параллельных изменениях. */
    public List<Order> readOrders(int count) throws SQLException {
        OrderValidator.validateCount(count);
        try (Connection connection = openConnection();
             var statement = connection.prepareStatement("SELECT " + COLUMNS + " FROM orders ORDER BY order_id LIMIT ?")) {
            statement.setInt(1, count);
            try (var result = statement.executeQuery()) {
                List<Order> orders = new ArrayList<>();
                while (result.next()) orders.add(readOrder(result));
                if (orders.size() != count) throw new IllegalArgumentException("В БД недостаточно заказов для выбранной длины");
                return List.copyOf(orders);
            }
        }
    }

    private static String readSchema(String name) throws SQLException {
        try (var input = Database.class.getResourceAsStream("/db/" + name)) {
            if (input == null) {
                throw new SQLException("Не найден ресурс схемы " + name + ". Выполните mvn compile");
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new SQLException("Не удалось прочитать схему SQLite", exception);
        }
    }

    private static Order readOrder(ResultSet result) throws SQLException {
        long batchId = result.getLong("batch_id");
        Long nullableBatchId = result.wasNull() ? null : batchId;
        return new Order(result.getLong("order_id"), result.getString("order_number"),
                result.getString("status_code"), result.getLong("amount_kopecks"), nullableBatchId,
                OffsetDateTime.parse(result.getString("created_at")),
                OffsetDateTime.parse(result.getString("updated_at")));
    }
}
