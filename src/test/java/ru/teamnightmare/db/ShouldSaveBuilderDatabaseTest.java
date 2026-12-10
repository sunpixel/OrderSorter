package ru.teamnightmare.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

// Перенесён из feature/sqlite-integration (898a327), логика теста сохранена.
// ПРЕДЛОЖЕНИЕ: назвать класс OrderBuilderIntegrationTest для согласованности имён.
// Текущее имя не мешает запуску Surefire: оно заканчивается на Test.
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
        // ПРЕДЛОЖЕНИЕ: после изменения Builder добавить отдельный интеграционный сценарий
        // автоматического создания; не заменять этот тест случайными недетерминированными данными.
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
        // ПРЕДЛОЖЕНИЕ: добавить отдельные сценарии с реальным batchId и нарушением FK.
        // Конкурентная генерация, уникальность AUTO-номеров и откат уже проверяются
        // в RandomDataSourceTest — здесь достаточно проверить границу Builder → Database.
    }
}
