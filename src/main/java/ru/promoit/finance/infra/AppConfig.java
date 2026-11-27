package ru.promoit.finance.infra;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record AppConfig(Path dataDirectory, int budgetWarningPercent, int passwordIterations) {

    public static final String DATA_DIR = "data.dir";
    public static final String WARNING_PERCENT = "alert.budget-warning-percent";
    public static final String PASSWORD_ITERATIONS = "security.password-iterations";

    public AppConfig {
        if (budgetWarningPercent < 1 || budgetWarningPercent > 100) {
            throw new IllegalArgumentException(WARNING_PERCENT + " должен быть от 1 до 100");
        }
        if (passwordIterations < 1000) {
            throw new IllegalArgumentException(PASSWORD_ITERATIONS + " должен быть не меньше 1000");
        }
    }

    public static AppConfig load(Path externalFile) {
        Properties properties = new Properties();
        try (InputStream stream = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (stream != null) {
                properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            }
            if (externalFile != null && Files.isRegularFile(externalFile)) {
                try (Reader reader = Files.newBufferedReader(externalFile, StandardCharsets.UTF_8)) {
                    properties.load(reader);
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Не удалось прочитать конфигурацию: " + e.getMessage(), e);
        }
        return fromProperties(properties);
    }

    public static AppConfig fromProperties(Properties properties) {
        return new AppConfig(
                Path.of(properties.getProperty(DATA_DIR, "data").trim()),
                integer(properties, WARNING_PERCENT, 80),
                integer(properties, PASSWORD_ITERATIONS, 65536));
    }

    private static int integer(Properties properties, String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Параметр " + key + " должен быть целым числом", e);
        }
    }
}
