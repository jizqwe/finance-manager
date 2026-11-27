package ru.promoit.finance.domain;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

public final class Category {

    private String name;
    private BigDecimal budget;

    public Category(String name) {
        this(name, null);
    }

    public Category(String name, BigDecimal budget) {
        this.name = Objects.requireNonNull(name, "name");
        setBudget(budget);
    }

    public String getName() {
        return name;
    }

    public Optional<BigDecimal> getBudget() {
        return Optional.ofNullable(budget);
    }

    public boolean hasBudget() {
        return budget != null;
    }

    public void setBudget(BigDecimal budget) {
        if (budget != null && budget.signum() < 0) {
            throw new IllegalArgumentException("budget must not be negative");
        }
        this.budget = budget;
    }

    public void clearBudget() {
        this.budget = null;
    }

    void rename(String newName) {
        this.name = Objects.requireNonNull(newName, "newName");
    }
}
