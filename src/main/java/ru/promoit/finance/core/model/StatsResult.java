package ru.promoit.finance.core.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record StatsResult(
        StatsQuery query,
        BigDecimal income,
        BigDecimal expense,
        Map<String, BigDecimal> incomeByCategory,
        Map<String, BigDecimal> expenseByCategory,
        List<String> unknownCategories,
        int operationsCount) {

    public boolean isEmpty() {
        return operationsCount == 0;
    }
}
