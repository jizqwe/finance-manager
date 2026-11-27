package ru.promoit.finance.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.promoit.finance.app.Main;
import ru.promoit.finance.infra.AppConfig;

class ConsoleAppIntegrationTest {

    @TempDir
    Path dir;

    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

    private ConsoleApp app(String input) {
        Properties properties = new Properties();
        properties.setProperty(AppConfig.DATA_DIR, dir.resolve("data").toString());
        properties.setProperty(AppConfig.PASSWORD_ITERATIONS, "1000");
        PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        return Main.createApp(AppConfig.fromProperties(properties), new BufferedReader(new StringReader(input)), out);
    }

    private String output() {
        String text = buffer.toString(StandardCharsets.UTF_8);
        buffer.reset();
        return text;
    }

    @Test
    void fullScenarioFromSpecification() {
        String script = String.join("\n",
                "register anna secret1",
                "expense 300 Еда",
                "expense 500 Еда",
                "expense 3000 Развлечения",
                "expense 3000 \"Коммунальные услуги\"",
                "expense 1500 Такси",
                "income 20000 Зарплата",
                "income 40000 Зарплата",
                "income 3000 Бонус",
                "budget set Еда 4000",
                "budget set Развлечения 3000",
                "budget set \"Коммунальные услуги\" 2500",
                "summary",
                "exit");
        app(script).run();
        String text = output();
        assertTrue(text.contains("Общий доход: 63,000.00"));
        assertTrue(text.contains("Общие расходы: 8,300.00"));
        assertTrue(text.contains("60,000.00"));
        assertTrue(text.contains("-500.00"));
        assertTrue(text.contains("3,200.00"));
        assertTrue(text.contains("Превышен бюджет по категории «Коммунальные услуги»"));
        assertTrue(text.contains("Расходы (8,300.00) превысили доходы (0.00)"));
        assertTrue(text.contains("Данные кошелька «anna» сохранены."));
        assertTrue(Files.exists(dir.resolve("data/wallets/anna.json")));
    }

    @Test
    void dataIsLoadedOnNextLogin() {
        app("register anna secret1\nincome 1000 Зарплата\nbudget set Еда 500\nexit\n").run();
        output();
        app("login anna secret1\nbalance\nbudgets\nexit\n").run();
        String text = output();
        assertTrue(text.contains("Загружено операций: 1, баланс: 1,000.00"));
        assertTrue(text.contains("Баланс:  1,000.00"));
        assertTrue(text.contains("Еда"));
        assertTrue(text.contains("500.00"));
    }

    @Test
    void wrongPasswordAndAccessWithoutLogin() {
        app("register anna secret1\nlogout\nlogin anna wrong\nincome 10 Бонус\nexit\n").run();
        String text = output();
        assertTrue(text.contains("Неверный логин или пароль."));
        assertTrue(text.contains("Сначала войдите"));
    }

    @Test
    void statsWithCategoriesAndUnknownCategory() {
        ConsoleApp app = app("");
        app.execute("register anna secret1");
        app.execute("expense 300 Еда");
        app.execute("expense 1500 Такси");
        app.execute("expense 900 Развлечения");
        output();
        app.execute("stats --categories \"Еда,Такси,Спорт\"");
        String text = output();
        assertTrue(text.contains("Категория «Спорт» не найдена"));
        assertTrue(text.contains("Расходы: 1,800.00"));
        app.execute("stats --categories Спорт");
        assertTrue(output().contains("Ни одна из указанных категорий не найдена"));
        app.execute("stats --from 2026-13-01");
        assertTrue(output().contains("Некорректная дата"));
    }

    @Test
    void friendlyValidationMessages() {
        ConsoleApp app = app("");
        app.execute("register anna secret1");
        output();
        app.execute("expense abc Еда");
        assertTrue(output().contains("Некорректная сумма"));
        app.execute("expense -5 Еда");
        assertTrue(output().contains("больше нуля"));
        app.execute("expense 10");
        assertTrue(output().contains("Не хватает аргументов"));
        app.execute("budget set Еда");
        assertTrue(output().contains("Не хватает аргументов"));
        app.execute("budget fly Еда 1");
        assertTrue(output().contains("Неизвестное действие"));
        app.execute("summary --verbose yes");
        assertTrue(output().contains("Неизвестный параметр"));
        app.execute("unknown");
        assertTrue(output().contains("Неизвестная команда"));
        app.execute("expense 10 \"Еда");
        assertTrue(output().contains("Незакрытая кавычка"));
        app.execute("help");
        assertTrue(output().contains("Примеры:"));
    }

    @Test
    void transferBetweenUsers() {
        ConsoleApp app = app("");
        app.execute("register ivan secret2");
        app.execute("logout");
        app.execute("register anna secret1");
        app.execute("income 1000 Зарплата");
        output();
        app.execute("transfer ivan 400 за обед");
        assertTrue(output().contains("Перевод выполнен"));
        app.execute("transfer ghost 1");
        assertTrue(output().contains("не найден"));
        app.execute("logout");
        app.execute("login ivan secret2");
        assertTrue(output().contains("баланс: 400.00"));
    }

    @Test
    void exportImportAndReportToFile() throws IOException {
        ConsoleApp app = app("");
        app.execute("register anna secret1");
        app.execute("income 5000 Зарплата");
        app.execute("expense 1200 Еда \"обед, ужин\"");
        app.execute("budget set Еда 3000");
        Path csv = dir.resolve("export/anna.csv");
        Path json = dir.resolve("export/anna.json");
        Path report = dir.resolve("export/report.txt");
        app.execute("export csv " + quoted(csv));
        app.execute("export json " + quoted(json));
        app.execute("summary --file " + quoted(report));
        assertTrue(Files.readString(report, StandardCharsets.UTF_8).contains("Общий доход: 5,000.00"));
        app.execute("logout");
        app.execute("register boris secret3");
        output();
        app.execute("import csv " + quoted(csv));
        assertTrue(output().contains("операций добавлено 2"));
        app.execute("import json " + quoted(json));
        assertTrue(output().contains("пропущено дубликатов 2"));
        app.execute("balance");
        assertTrue(output().contains("Баланс:  3,800.00"));
        app.execute("import xml " + quoted(json));
        assertTrue(output().contains("Неизвестный формат"));
        app.execute("import csv " + quoted(dir.resolve("missing.csv")));
        assertTrue(output().contains("Файл не найден"));
    }

    private static String quoted(Path path) {
        return "\"" + path + "\"";
    }

    @Test
    void categoryManagementAndHistory() {
        ConsoleApp app = app("");
        app.execute("register anna secret1");
        app.execute("category add Спорт");
        app.execute("expense 100 Кафе");
        output();
        app.execute("category rename Кафе Рестораны");
        assertTrue(output().contains("переименована в «Рестораны»"));
        app.execute("category delete Рестораны");
        assertTrue(output().contains("есть операции"));
        app.execute("category delete Спорт");
        assertTrue(output().contains("Категория удалена."));
        app.execute("history");
        String history = output();
        assertTrue(history.contains("Рестораны"));
        assertFalse(history.contains("Кафе"));
        app.execute("exit");
        app.shutdown();
        assertNull(app.currentUser());
        assertEquals(1, dir.resolve("data/wallets").toFile().list().length);
    }
}
