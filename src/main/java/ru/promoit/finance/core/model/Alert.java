package ru.promoit.finance.core.model;

import java.util.Objects;

public record Alert(Level level, String message) {

    public Alert {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(message, "message");
    }

    public static Alert warning(String message) {
        return new Alert(Level.WARNING, message);
    }

    public static Alert critical(String message) {
        return new Alert(Level.CRITICAL, message);
    }

    public enum Level {
        WARNING,
        CRITICAL
    }
}
