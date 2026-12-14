package ru.teamnightmare.model;

import ru.teamnightmare.db.Database;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

// Перенесён из feature/sqlite-integration (898a327), логика теста сохранена.
// ПРЕДЛОЖЕНИЕ: объединить этот исторический сценарий с новым OrderBuilderIntegrationTest.
// Оба теста сохранены при интеграции, чтобы не удалять работу автора молча.
class ShouldSaveBuilderDatabaseTest {

    // Правильно: тест изолирован во временной базе, рабочий DB_PATH не используется.
    @TempDir
    Path tempDir;

    @Test
    void shouldSaveBuiltOrderToDatabase() throws Exception {

        // 1. Создаём временную базу данных
        Database database = Database.at(tempDir.resolve("test.db"));

        // 2. Создаём таблицы
        database.initialize();

        // 3. Собираем заказ через Builder
        OrderBuilder.OrderData orderData = new OrderBuilder()
                .orderNumber("ORDER-001")
                .amountKopecks(150000L)
                .batchId(null)
                .build();

        // 4. Сохраняем заказ в SQLite
        // ОГРАНИЧЕНИЕ: это сценарий с номером от вызывающего кода, не генерация номера БД.
        // Автоматическое создание проверяется отдельно в OrderBuilderIntegrationTest
        // и RandomDataSourceTest; здесь сохранён исходный ручной сценарий.
        Order savedOrder = database.createOrder(
                orderData.orderNumber(),
                orderData.amountKopecks(),
                orderData.batchId()
        );

        // 5. Получаем заказ повторно из базы
        Order loadedOrder = database.findOrder(savedOrder.orderId())
                .orElseThrow(() -> new AssertionError("Заказ не найден в базе"));

        // 6. Проверяем данные, прочитанные из базы
        assertEquals(savedOrder.orderId(), loadedOrder.orderId());
        assertEquals("ORDER-001", loadedOrder.orderNumber());
        assertEquals(150000L, loadedOrder.amountKopecks());
        assertEquals("NEW", loadedOrder.statusCode());
        assertNull(loadedOrder.batchId());
        assertNotNull(loadedOrder.createdAt());
        assertNotNull(loadedOrder.updatedAt());
        // ПРЕДЛОЖЕНИЕ: дополнительно assertEquals(savedOrder, loadedOrder), чтобы проверить
        // совпадение всех возвращённых полей, включая даты, а не только их наличие.
        // Сценарии с реальным batchId и нарушением FK добавлены в OrderBuilderIntegrationTest.
        // Конкурентная генерация, уникальность AUTO-номеров и откат уже проверяются
        // в RandomDataSourceTest — здесь достаточно проверить границу Builder → Database.
    }
}
