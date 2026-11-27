package ru.promoit.finance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.promoit.finance.support.TestEnv.money;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.promoit.finance.core.exception.NotFoundException;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.core.model.Alert;
import ru.promoit.finance.core.model.BudgetResult;
import ru.promoit.finance.core.model.OperationResult;
import ru.promoit.finance.domain.Operation;
import ru.promoit.finance.domain.Wallet;
import ru.promoit.finance.support.TestEnv;

class WalletServiceTest {

    @TempDir
    Path dir;

    private TestEnv env;
    private WalletService wallets;

    @BeforeEach
    void setUp() {
        env = new TestEnv(dir);
        wallets = env.wallets;
        env.auth.register("anna", "secret1");
        env.auth.register("ivan", "secret2");
    }

    @Test
    void addsIncomeAndExpenseAndKeepsBalance() {
        wallets.addIncome("anna", money("1000"), "Зарплата", "аванс");
        OperationResult expense = wallets.addExpense("anna", money("250.50"), "Еда", "");
        Wallet wallet = wallets.open("anna");
        assertEquals(money("1000.00"), wallet.totalIncome());
        assertEquals(money("250.50"), wallet.totalExpense());
        assertEquals(money("749.50"), wallet.balance());
        assertTrue(expense.categoryCreated());
        assertEquals(2, wallet.getOperations().size());
    }

    @Test
    void categoriesAreCaseInsensitive() {
        wallets.addExpense("anna", money("100"), "Еда", "");
        OperationResult second = wallets.addExpense("anna", money("50"), "еДА", "");
        assertFalse(second.categoryCreated());
        assertEquals("Еда", second.operation().category());
        assertEquals(1, wallets.open("anna").getCategories().size());
    }

    @Test
    void walletsAreIsolatedBetweenUsers() {
        wallets.addIncome("anna", money("500"), "Зарплата", "");
        wallets.addIncome("ivan", money("100"), "Бонус", "");
        assertEquals(money("500.00"), wallets.open("anna").balance());
        assertEquals(money("100.00"), wallets.open("ivan").balance());
        assertFalse(wallets.open("ivan").hasCategory("Зарплата"));
    }

    @Test
    void budgetExceededProducesCriticalAlert() {
        wallets.addIncome("anna", money("10000"), "Зарплата", "");
        wallets.setBudget("anna", "Коммунальные услуги", money("2500"));
        OperationResult result = wallets.addExpense("anna", money("3000"), "Коммунальные услуги", "");
        assertTrue(result.alerts().stream().anyMatch(a -> a.level() == Alert.Level.CRITICAL
                && a.message().contains("Превышен бюджет") && a.message().contains("500.00")));
    }

    @Test
    void warnsWhenBudgetReachesEightyPercent() {
        wallets.addIncome("anna", money("10000"), "Зарплата", "");
        wallets.setBudget("anna", "Еда", money("1000"));
        assertTrue(wallets.addExpense("anna", money("700"), "Еда", "").alerts().isEmpty());
        List<Alert> alerts = wallets.addExpense("anna", money("150"), "Еда", "").alerts();
        assertEquals(1, alerts.size());
        assertEquals(Alert.Level.WARNING, alerts.get(0).level());
        assertTrue(alerts.get(0).message().contains("85%"));
    }

    @Test
    void warnsWhenExpensesExceedIncome() {
        wallets.addIncome("anna", money("100"), "Зарплата", "");
        List<Alert> alerts = wallets.addExpense("anna", money("150"), "Такси", "").alerts();
        assertTrue(alerts.stream().anyMatch(a -> a.message().contains("превысили доходы")));
        List<Alert> zero = wallets.addIncome("anna", money("50"), "Бонус", "").alerts();
        assertTrue(zero.isEmpty());
        assertTrue(wallets.alerts("anna").stream().anyMatch(a -> a.message().contains("равен нулю")));
    }

    @Test
    void settingBudgetBelowSpentAlertsImmediately() {
        wallets.addIncome("anna", money("5000"), "Зарплата", "");
        wallets.addExpense("anna", money("3000"), "Развлечения", "");
        BudgetResult result = wallets.setBudget("anna", "развлечения", money("2000"));
        assertFalse(result.categoryCreated());
        assertEquals(1, result.alerts().size());
    }

    @Test
    void renamesCategoryAndUpdatesOperations() {
        wallets.addExpense("anna", money("300"), "Еда", "");
        wallets.setBudget("anna", "Еда", money("4000"));
        wallets.renameCategory("anna", "Еда", "Продукты");
        Wallet wallet = wallets.open("anna");
        assertFalse(wallet.hasCategory("Еда"));
        assertEquals("Продукты", wallet.getOperations().get(0).category());
        assertEquals(money("300.00"), wallet.spentIn("Продукты"));
        assertEquals(money("4000.00"), wallet.findCategory("Продукты").orElseThrow().getBudget().orElseThrow());
    }

    @Test
    void validatesCategoryManagement() {
        wallets.addExpense("anna", money("300"), "Еда", "");
        wallets.addCategory("anna", "Такси");
        assertThrows(ValidationException.class, () -> wallets.addCategory("anna", "такси"));
        assertThrows(ValidationException.class, () -> wallets.renameCategory("anna", "Еда", "Такси"));
        assertThrows(NotFoundException.class, () -> wallets.renameCategory("anna", "Спорт", "Фитнес"));
        assertThrows(ValidationException.class, () -> wallets.deleteCategory("anna", "Еда"));
        wallets.deleteCategory("anna", "Такси");
        assertFalse(wallets.open("anna").hasCategory("Такси"));
        assertThrows(ValidationException.class, () -> wallets.removeBudget("anna", "Еда"));
        assertThrows(NotFoundException.class, () -> wallets.removeBudget("anna", "Спорт"));
    }

    @Test
    void transferCreatesExpenseAndIncomeForRecipient() {
        wallets.addIncome("anna", money("2000"), "Зарплата", "");
        OperationResult result = wallets.transfer("anna", "IVAN", money("500"), "долг");
        assertEquals(money("1500.00"), wallets.open("anna").balance());
        assertTrue(result.operation().description().contains("ivan"));
        Wallet ivan = wallets.open("ivan");
        assertEquals(money("500.00"), ivan.balance());
        Operation income = ivan.getOperations().get(0);
        assertTrue(income.isIncome());
        assertEquals(WalletService.TRANSFER_CATEGORY, income.category());
        assertTrue(income.description().contains("anna"));
    }

    @Test
    void transferToOfflineUserIsPersisted() {
        wallets.addIncome("anna", money("1000"), "Зарплата", "");
        wallets.transfer("anna", "ivan", money("300"), "");
        TestEnv fresh = new TestEnv(dir);
        assertEquals(money("300.00"), fresh.wallets.open("ivan").balance());
        assertEquals(money("700.00"), fresh.wallets.open("anna").balance());
    }

    @Test
    void transferValidation() {
        wallets.addIncome("anna", money("100"), "Зарплата", "");
        assertThrows(NotFoundException.class, () -> wallets.transfer("anna", "ghost", money("10"), ""));
        assertThrows(ValidationException.class, () -> wallets.transfer("anna", "anna", money("10"), ""));
        assertThrows(ValidationException.class, () -> wallets.transfer("anna", "ivan", money("1000"), ""));
        assertThrows(ValidationException.class, () -> wallets.transfer("anna", "ivan", money("-1"), ""));
        assertEquals(money("100.00"), wallets.open("anna").balance());
    }

    @Test
    void walletIsSavedOnCloseAndLoadedOnOpen() {
        wallets.addIncome("anna", money("63000"), "Зарплата", "");
        wallets.addExpense("anna", money("300"), "Еда", "обед");
        wallets.setBudget("anna", "Еда", money("4000"));
        wallets.close("anna");
        TestEnv restarted = new TestEnv(dir);
        Wallet loaded = restarted.wallets.open("anna");
        assertEquals(2, loaded.getOperations().size());
        assertEquals(money("62700.00"), loaded.balance());
        assertEquals("обед", loaded.getOperations().get(1).description());
        assertEquals(money("4000.00"), loaded.findCategory("еда").orElseThrow().getBudget().orElseThrow());
    }

    @Test
    void historyReturnsLatestOperations() {
        for (int i = 1; i <= 5; i++) {
            wallets.addIncome("anna", money(String.valueOf(i)), "Бонус", "#" + i);
        }
        List<Operation> last = wallets.history("anna", 2);
        assertEquals(2, last.size());
        assertEquals("#5", last.get(1).description());
        assertThrows(ValidationException.class, () -> wallets.history("anna", 0));
    }
}
