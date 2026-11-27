package ru.promoit.finance.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;
import ru.promoit.finance.core.exception.ValidationException;

public final class Validation {

    public static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000000");
    public static final int MAX_CATEGORY_LENGTH = 40;
    public static final int MAX_DESCRIPTION_LENGTH = 200;

    private static final Pattern LOGIN = Pattern.compile("[a-z0-9_.-]{3,32}");
    private static final Pattern CONTROL_CHARS = Pattern.compile("\\p{Cntrl}");

    private Validation() {
    }

    public static BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Не указана сумма.");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new ValidationException("Некорректная сумма: «" + raw + "». Пример: 1500 или 99.90");
        }
        return requireAmount(value);
    }

    public static BigDecimal requireAmount(BigDecimal value) {
        if (value == null) {
            throw new ValidationException("Не указана сумма.");
        }
        if (value.signum() <= 0) {
            throw new ValidationException("Сумма должна быть больше нуля.");
        }
        if (value.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("Сумма может содержать не более двух знаков после запятой.");
        }
        if (value.compareTo(MAX_AMOUNT) > 0) {
            throw new ValidationException("Слишком большая сумма: максимум " + MAX_AMOUNT.toPlainString() + ".");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal requireBudget(BigDecimal value) {
        if (value == null) {
            throw new ValidationException("Не указан размер бюджета.");
        }
        if (value.signum() == 0) {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        }
        return requireAmount(value);
    }

    public static BigDecimal parseBudget(String raw) {
        if (raw != null && raw.trim().matches("0+([.,]0{1,2})?")) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }
        return parseAmount(raw);
    }

    public static String category(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Не указано название категории.");
        }
        String name = raw.trim().replaceAll("\\s+", " ");
        if (name.length() > MAX_CATEGORY_LENGTH) {
            throw new ValidationException("Название категории длиннее " + MAX_CATEGORY_LENGTH + " символов.");
        }
        if (CONTROL_CHARS.matcher(name).find() || name.contains(",") || name.contains("\"")) {
            throw new ValidationException("Название категории не должно содержать запятые, кавычки и спецсимволы.");
        }
        return name;
    }

    public static String description(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim();
        if (text.length() > MAX_DESCRIPTION_LENGTH) {
            throw new ValidationException("Описание длиннее " + MAX_DESCRIPTION_LENGTH + " символов.");
        }
        if (CONTROL_CHARS.matcher(text).find()) {
            throw new ValidationException("Описание содержит недопустимые символы.");
        }
        return text;
    }

    public static String login(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Не указан логин.");
        }
        String login = raw.trim().toLowerCase(Locale.ROOT);
        if (!LOGIN.matcher(login).matches()) {
            throw new ValidationException("Логин: 3–32 символа, латинские буквы, цифры, «_», «.», «-».");
        }
        return login;
    }

    public static String password(String raw) {
        if (raw == null || raw.length() < 4) {
            throw new ValidationException("Пароль должен содержать не менее 4 символов.");
        }
        if (raw.length() > 64 || raw.chars().anyMatch(Character::isWhitespace)) {
            throw new ValidationException("Пароль: до 64 символов, без пробелов.");
        }
        return raw;
    }

    public static LocalDate date(String raw) {
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            throw new ValidationException("Некорректная дата: «" + raw + "». Формат: ГГГГ-ММ-ДД, например 2026-01-31");
        }
    }
}
