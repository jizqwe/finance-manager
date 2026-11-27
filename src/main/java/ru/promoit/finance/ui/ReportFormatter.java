package ru.promoit.finance.ui;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import ru.promoit.finance.core.Money;
import ru.promoit.finance.core.model.Alert;
import ru.promoit.finance.core.model.BudgetStatus;
import ru.promoit.finance.core.model.StatsResult;
import ru.promoit.finance.core.model.Summary;
import ru.promoit.finance.domain.Category;
import ru.promoit.finance.domain.Operation;
import ru.promoit.finance.domain.Wallet;

public final class ReportFormatter {

    private static final String NL = System.lineSeparator();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public String summary(String owner, Summary summary) {
        StringBuilder out = new StringBuilder();
        out.append("Отчёт по кошельку: ").append(owner).append(NL);
        out.append("Общий доход: ").append(Money.format(summary.totalIncome())).append(NL);
        out.append("Доходы по категориям:").append(NL).append(amounts(summary.incomeByCategory()));
        out.append("Общие расходы: ").append(Money.format(summary.totalExpense())).append(NL);
        out.append("Расходы по категориям:").append(NL).append(amounts(summary.expenseByCategory()));
        out.append("Бюджет по категориям:").append(NL).append(budgets(summary.budgets()));
        out.append("Баланс: ").append(Money.format(summary.balance())).append(NL);
        return out.toString();
    }

    public String budgets(List<BudgetStatus> budgets) {
        if (budgets.isEmpty()) {
            return "  бюджеты не установлены (команда: budget set <категория> <сумма>)" + NL;
        }
        TextTable table = new TextTable("Категория", "Бюджет", "Потрачено", "Оставшийся бюджет", "Статус")
                .alignRight(1, 2, 3);
        for (BudgetStatus status : budgets) {
            table.row(status.category(), Money.format(status.limit()), Money.format(status.spent()),
                    Money.format(status.remaining()), budgetState(status));
        }
        return table.render("  ");
    }

    public String stats(StatsResult result) {
        StringBuilder out = new StringBuilder();
        out.append("Статистика");
        if (result.query().hasCategoryFilter()) {
            out.append(" по категориям: ").append(String.join(", ", result.query().categories()));
        }
        if (result.query().from() != null || result.query().to() != null) {
            out.append(" за период ").append(result.query().from() == null ? "…" : result.query().from())
                    .append(" — ").append(result.query().to() == null ? "…" : result.query().to());
        }
        out.append(NL);
        if (result.isEmpty()) {
            out.append("  Нет операций, подходящих под условия.").append(NL);
            return out.toString();
        }
        out.append("Доходы: ").append(Money.format(result.income())).append(NL)
                .append(amounts(result.incomeByCategory()));
        out.append("Расходы: ").append(Money.format(result.expense())).append(NL)
                .append(amounts(result.expenseByCategory()));
        out.append("Операций: ").append(result.operationsCount()).append(NL);
        return out.toString();
    }

    public String history(List<Operation> operations) {
        if (operations.isEmpty()) {
            return "Операций пока нет." + NL;
        }
        TextTable table = new TextTable("Дата", "Тип", "Категория", "Сумма", "Описание").alignRight(3);
        for (Operation op : operations) {
            String sign = op.isIncome() ? "+" : "-";
            table.row(TIME.format(op.timestamp()), op.type().title(), op.category(),
                    sign + Money.format(op.amount()), op.description());
        }
        return table.render("");
    }

    public String categories(Wallet wallet) {
        Collection<Category> categories = wallet.getCategories();
        if (categories.isEmpty()) {
            return "Категорий пока нет. Создайте: category add <название>" + NL;
        }
        TextTable table = new TextTable("Категория", "Бюджет", "Расходы", "Доходы").alignRight(1, 2, 3);
        for (Category category : categories) {
            String name = category.getName();
            String key = Wallet.key(name);
            BigDecimal income = wallet.sum(op -> op.isIncome() && Wallet.key(op.category()).equals(key));
            table.row(name, category.getBudget().map(Money::format).orElse("—"),
                    Money.format(wallet.spentIn(name)), Money.format(income));
        }
        return table.render("");
    }

    public String alert(Alert alert) {
        return (alert.level() == Alert.Level.CRITICAL ? "[!!!] " : "[!] ") + alert.message();
    }

    private static String budgetState(BudgetStatus status) {
        if (status.exceeded()) {
            return "превышен";
        }
        if (status.limit().signum() == 0) {
            return "0%";
        }
        return status.percentUsed() + "%";
    }

    private static String amounts(Map<String, BigDecimal> values) {
        if (values.isEmpty()) {
            return "  нет данных" + NL;
        }
        TextTable table = new TextTable("Категория", "Сумма").alignRight(1);
        values.forEach((category, amount) -> table.row(category, Money.format(amount)));
        return table.render("  ");
    }
}
