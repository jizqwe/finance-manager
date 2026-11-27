package ru.promoit.finance.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record Operation(UUID id, OperationType type, String category, BigDecimal amount, LocalDateTime timestamp,
                        String description) {

    public Operation {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(timestamp, "timestamp");
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        description = description == null ? "" : description;
    }

    public Operation withCategory(String newCategory) {
        return new Operation(id, type, newCategory, amount, timestamp, description);
    }

    public boolean isIncome() {
        return type == OperationType.INCOME;
    }

    public boolean isExpense() {
        return type == OperationType.EXPENSE;
    }
}
