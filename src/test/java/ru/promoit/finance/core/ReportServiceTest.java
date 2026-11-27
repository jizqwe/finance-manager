package ru.promoit.finance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.promoit.finance.support.TestEnv.money;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.core.model.BudgetStatus;
import ru.promoit.finance.core.model.StatsQuery;
import ru.promoit.finance.core.model.StatsResult;
import ru.promoit.finance.core.model.Summary;
import ru.promoit.finance.support.TestEnv;

class ReportServiceTest {

    @TempDir
    Path dir;

    private TestEnv env;

    @BeforeEach
    void setUp() {
        env = new TestEnv(dir);
        env.auth.register("anna", "secret1");
        WalletService w = env.wallets;
        w.addExpense("anna", money("300"), "Еда", "");
        w.addExpense("anna", money("500"), "Еда", "");
        w.addExpense("anna", money("3000"), "Развлечения", "");
        w.addExpense("anna", money("3000"), "Коммунальные услуги", "");
        w.addExpense("anna", money("1500"), "Такси", "");
        w.addIncome("anna", money("20000"), "Зарплата", "");
        w.addIncome("anna", money("40000"), "Зарплата", "");
        w.addIncome("anna", money("3000"), "Бонус", "");
        w.setBudget("anna", "Еда", money("4000"));
        w.setBudget("anna", "Развлечения", money("3000"));
        w.setBudget("anna", "Коммунальные услуги", money("2500"));
    }

    @Test
    void summaryMatchesExampleFromSpecification() {
        Summary summary = env.reports.summary(env.wallets.open("anna"));
        assertEquals(money("63000.00"), summary.totalIncome());
        assertEquals(money("8300.00"), summary.totalExpense());
        assertEquals(money("60000.00"), summary.incomeByCategory().get("Зарплата"));
        assertEquals(money("3000.00"), summary.incomeByCategory().get("Бонус"));
        Map<String, BudgetStatus> budgets = summary.budgets().stream()
                .collect(Collectors.toMap(BudgetStatus::category, b -> b));
        assertEquals(money("-500.00"), budgets.get("Коммунальные услуги").remaining());
        assertEquals(money("3200.00"), budgets.get("Еда").remaining());
        assertEquals(money("0.00"), budgets.get("Развлечения").remaining());
        assertEquals(3, budgets.size());
    }

    @Test
    void statsBySeveralCategories() {
        StatsResult result = env.reports.stats(env.wallets.open("anna"),
                new StatsQuery(List.of("еда", "Такси"), null, null));
        assertEquals(money("2300.00"), result.expense());
        assertEquals(money("0"), result.income());
        assertEquals(3, result.operationsCount());
        assertTrue(result.unknownCategories().isEmpty());
    }

    @Test
    void statsReportsUnknownCategories() {
        StatsResult result = env.reports.stats(env.wallets.open("anna"),
                new StatsQuery(List.of("Еда", "Спорт"), null, null));
        assertEquals(List.of("Спорт"), result.unknownCategories());
        assertEquals(money("800.00"), result.expense());
    }

    @Test
    void statsByPeriod() {
        env.clock.set(Instant.parse("2026-04-02T09:00:00Z"));
        env.wallets.addExpense("anna", money("700"), "Еда", "апрель");
        StatsResult april = env.reports.stats(env.wallets.open("anna"),
                new StatsQuery(List.of(), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)));
        assertEquals(1, april.operationsCount());
        assertEquals(money("700.00"), april.expense());
        StatsResult march = env.reports.stats(env.wallets.open("anna"),
                new StatsQuery(List.of("Еда"), null, LocalDate.of(2026, 3, 31)));
        assertEquals(money("800.00"), march.expense());
        assertThrows(ValidationException.class, () -> env.reports.stats(env.wallets.open("anna"),
                new StatsQuery(List.of(), LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 1))));
    }
}
