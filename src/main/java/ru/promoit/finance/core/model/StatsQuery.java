package ru.promoit.finance.core.model;

import java.time.LocalDate;
import java.util.List;

public record StatsQuery(List<String> categories, LocalDate from, LocalDate to) {

    public StatsQuery {
        categories = categories == null ? List.of() : List.copyOf(categories);
    }

    public static StatsQuery all() {
        return new StatsQuery(List.of(), null, null);
    }

    public boolean hasCategoryFilter() {
        return !categories.isEmpty();
    }
}
