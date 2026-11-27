package ru.promoit.finance.core.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record BudgetStatus(String category, BigDecimal limit, BigDecimal spent) {

    public BigDecimal remaining() {
        return limit.subtract(spent);
    }

    public boolean exceeded() {
        return spent.compareTo(limit) > 0;
    }

    public int percentUsed() {
        if (limit.signum() == 0) {
            return spent.signum() > 0 ? Integer.MAX_VALUE : 0;
        }
        return spent.multiply(BigDecimal.valueOf(100)).divide(limit, 0, RoundingMode.DOWN).intValue();
    }
}
