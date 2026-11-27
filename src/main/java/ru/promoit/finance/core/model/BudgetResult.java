package ru.promoit.finance.core.model;

import java.util.List;
import ru.promoit.finance.domain.Category;

public record BudgetResult(Category category, boolean categoryCreated, List<Alert> alerts) {

    public BudgetResult {
        alerts = List.copyOf(alerts);
    }
}
