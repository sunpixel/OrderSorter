package ru.teamnightmare;

import ru.teamnightmare.db.Database;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

/** Инициализирует локальную базу и запускает циклическое консольное меню. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        // Одинаковая кодировка русских сообщений в IDE и при перенаправлении вывода в Windows.
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));
        try {
            Database database = Database.fromEnvironment();
            database.initialize();
            System.out.println("Файл SQLite: " + database.path());
            new ru.teamnightmare.ui.Menu(database,
                    new java.io.BufferedReader(new java.io.InputStreamReader(System.in, StandardCharsets.UTF_8)),
                    new java.io.PrintWriter(System.out, true)).run();
        } catch (IllegalArgumentException exception) {
            System.err.println("Ошибка настройки: " + exception.getMessage());
            System.exit(1);
        } catch (java.io.IOException exception) {
            System.err.println("Не удалось прочитать консольный ввод");
            System.exit(1);
        } catch (SQLException exception) {
            // Полный текст исключения может содержать пользовательские данные.
            System.err.println("Ошибка SQLite. Код: " + exception.getErrorCode());
            System.err.println("Проверьте путь, права на каталог, блокировку файла и версию схемы. См. ReadMe.md.");
            System.exit(1);
        }
    }
}
