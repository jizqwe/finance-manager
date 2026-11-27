package ru.promoit.finance.core;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import ru.promoit.finance.core.model.Alert;
import ru.promoit.finance.core.model.BudgetStatus;
import ru.promoit.finance.domain.Category;
import ru.promoit.finance.domain.Wallet;

public final class AlertService {

    private final int warningPercent;

    public AlertService(int warningPercent) {
        if (warningPercent < 1 || warningPercent > 100) {
            throw new IllegalArgumentException("warningPercent must be between 1 and 100");
        }
        this.warningPercent = warningPercent;
    }

    public List<Alert> afterExpense(Wallet wallet, String categoryName) {
        List<Alert> alerts = new ArrayList<>();
        wallet.findCategory(categoryName).ifPresent(category -> budgetAlert(wallet, category, alerts));
        balanceAlerts(wallet, alerts);
        return alerts;
    }

    public List<Alert> afterBudgetChange(Wallet wallet, String categoryName) {
        List<Alert> alerts = new ArrayList<>();
        wallet.findCategory(categoryName).ifPresent(category -> budgetAlert(wallet, category, alerts));
        return alerts;
    }

    public List<Alert> overview(Wallet wallet) {
        List<Alert> alerts = new ArrayList<>();
        for (Category category : wallet.getCategories()) {
            budgetAlert(wallet, category, alerts);
        }
        balanceAlerts(wallet, alerts);
        return alerts;
    }

    private void budgetAlert(Wallet wallet, Category category, List<Alert> alerts) {
        if (!category.hasBudget()) {
            return;
        }
        BudgetStatus status = new BudgetStatus(category.getName(), category.getBudget().orElseThrow(),
                wallet.spentIn(category.getName()));
        if (status.exceeded()) {
            alerts.add(Alert.critical("Превышен бюджет по категории «" + category.getName() + "»: лимит "
                    + Money.format(status.limit()) + ", потрачено " + Money.format(status.spent())
                    + ", перерасход " + Money.format(status.remaining().negate()) + "."));
        } else if (status.limit().signum() > 0 && status.percentUsed() >= warningPercent) {
            alerts.add(Alert.warning("Израсходовано " + status.percentUsed() + "% бюджета по категории «"
                    + category.getName() + "», осталось " + Money.format(status.remaining()) + "."));
        }
    }

    private void balanceAlerts(Wallet wallet, List<Alert> alerts) {
        BigDecimal income = wallet.totalIncome();
        BigDecimal expense = wallet.totalExpense();
        int comparison = expense.compareTo(income);
        if (comparison > 0) {
            alerts.add(Alert.critical("Расходы (" + Money.format(expense) + ") превысили доходы ("
                    + Money.format(income) + "). Баланс: " + Money.format(income.subtract(expense)) + "."));
        } else if (comparison == 0 && expense.signum() > 0) {
            alerts.add(Alert.warning("Баланс кошелька равен нулю."));
        }
    }
}
