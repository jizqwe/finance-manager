package ru.promoit.finance.core.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record Summary(
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal balance,
        Map<String, BigDecimal> incomeByCategory,
        Map<String, BigDecimal> expenseByCategory,
        List<BudgetStatus> budgets) {
}
