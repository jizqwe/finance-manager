package ru.promoit.finance.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.core.model.BudgetStatus;
import ru.promoit.finance.core.model.StatsQuery;
import ru.promoit.finance.core.model.StatsResult;
import ru.promoit.finance.core.model.Summary;
import ru.promoit.finance.domain.Category;
import ru.promoit.finance.domain.Operation;
import ru.promoit.finance.domain.Wallet;

public final class ReportService {

    public Summary summary(Wallet wallet) {
        List<Operation> operations = wallet.getOperations();
        return new Summary(
                wallet.totalIncome(),
                wallet.totalExpense(),
                wallet.balance(),
                byCategory(operations, Operation::isIncome),
                byCategory(operations, Operation::isExpense),
                budgets(wallet));
    }

    public List<BudgetStatus> budgets(Wallet wallet) {
        List<BudgetStatus> result = new ArrayList<>();
        for (Category category : wallet.getCategories()) {
            category.getBudget().ifPresent(limit ->
                    result.add(new BudgetStatus(category.getName(), limit, wallet.spentIn(category.getName()))));
        }
        return result;
    }

    public StatsResult stats(Wallet wallet, StatsQuery query) {
        if (query.from() != null && query.to() != null && query.from().isAfter(query.to())) {
            throw new ValidationException("Дата начала периода позже даты окончания.");
        }
        Set<String> keys = new LinkedHashSet<>();
        List<String> unknown = new ArrayList<>();
        for (String requested : query.categories()) {
            String name = requested.trim();
            if (name.isEmpty()) {
                continue;
            }
            if (wallet.hasCategory(name)) {
                keys.add(Wallet.key(name));
            } else {
                unknown.add(name);
            }
        }
        Predicate<Operation> filter = op -> inPeriod(op.timestamp().toLocalDate(), query.from(), query.to());
        if (query.hasCategoryFilter()) {
            filter = filter.and(op -> keys.contains(Wallet.key(op.category())));
        }
        List<Operation> selected = wallet.getOperations().stream().filter(filter).toList();
        BigDecimal income = sum(selected, Operation::isIncome);
        BigDecimal expense = sum(selected, Operation::isExpense);
        return new StatsResult(query, income, expense, byCategory(selected, Operation::isIncome),
                byCategory(selected, Operation::isExpense), unknown, selected.size());
    }

    private static boolean inPeriod(LocalDate date, LocalDate from, LocalDate to) {
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }

    private static BigDecimal sum(List<Operation> operations, Predicate<Operation> filter) {
        return operations.stream().filter(filter).map(Operation::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Map<String, BigDecimal> byCategory(List<Operation> operations, Predicate<Operation> filter) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        for (Operation operation : operations) {
            if (filter.test(operation)) {
                result.merge(operation.category(), operation.amount(), BigDecimal::add);
            }
        }
        return result;
    }
}
