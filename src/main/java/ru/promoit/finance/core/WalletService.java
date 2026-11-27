package ru.promoit.finance.core;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import ru.promoit.finance.core.exception.NotFoundException;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.core.model.Alert;
import ru.promoit.finance.core.model.BudgetResult;
import ru.promoit.finance.core.model.ImportResult;
import ru.promoit.finance.core.model.OperationResult;
import ru.promoit.finance.core.model.WalletSnapshot;
import ru.promoit.finance.core.port.UserRepository;
import ru.promoit.finance.core.port.WalletRepository;
import ru.promoit.finance.domain.Category;
import ru.promoit.finance.domain.Operation;
import ru.promoit.finance.domain.OperationType;
import ru.promoit.finance.domain.Wallet;

public final class WalletService {

    public static final String TRANSFER_CATEGORY = "Переводы";

    private final WalletRepository wallets;
    private final UserRepository users;
    private final AlertService alertService;
    private final Clock clock;
    private final Map<String, Wallet> opened = new HashMap<>();

    public WalletService(WalletRepository wallets, UserRepository users, AlertService alertService, Clock clock) {
        this.wallets = Objects.requireNonNull(wallets, "wallets");
        this.users = Objects.requireNonNull(users, "users");
        this.alertService = Objects.requireNonNull(alertService, "alertService");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Wallet open(String login) {
        return opened.computeIfAbsent(login, l -> wallets.load(l).orElseGet(() -> new Wallet(l)));
    }

    public void save(String login) {
        Wallet wallet = opened.get(login);
        if (wallet != null) {
            wallets.save(wallet);
        }
    }

    public void close(String login) {
        save(login);
        opened.remove(login);
    }

    public void saveAll() {
        opened.values().forEach(wallets::save);
    }

    public OperationResult addIncome(String login, BigDecimal amount, String category, String description) {
        return addOperation(login, OperationType.INCOME, amount, category, description);
    }

    public OperationResult addExpense(String login, BigDecimal amount, String category, String description) {
        return addOperation(login, OperationType.EXPENSE, amount, category, description);
    }

    public OperationResult addOperation(String login, OperationType type, BigDecimal amount, String rawCategory,
                                        String rawDescription) {
        Wallet wallet = open(login);
        BigDecimal value = Validation.requireAmount(amount);
        String category = Validation.category(rawCategory);
        String description = Validation.description(rawDescription);
        boolean created = !wallet.hasCategory(category);
        Operation operation = wallet.addOperation(newOperation(type, category, value, description));
        List<Alert> alerts = type == OperationType.EXPENSE
                ? alertService.afterExpense(wallet, operation.category())
                : List.of();
        return new OperationResult(operation, created, alerts);
    }

    public Category addCategory(String login, String rawName) {
        Wallet wallet = open(login);
        String name = Validation.category(rawName);
        if (wallet.hasCategory(name)) {
            throw new ValidationException("Категория «" + name + "» уже существует.");
        }
        return wallet.addCategory(name);
    }

    public Category renameCategory(String login, String rawOld, String rawNew) {
        Wallet wallet = open(login);
        String oldName = Validation.category(rawOld);
        String newName = Validation.category(rawNew);
        requireCategory(wallet, oldName);
        boolean sameKey = Wallet.key(oldName).equals(Wallet.key(newName));
        if (!sameKey && wallet.hasCategory(newName)) {
            throw new ValidationException("Категория «" + newName + "» уже существует.");
        }
        wallet.renameCategory(oldName, newName);
        return requireCategory(wallet, newName);
    }

    public void deleteCategory(String login, String rawName) {
        Wallet wallet = open(login);
        String name = Validation.category(rawName);
        Category category = requireCategory(wallet, name);
        if (wallet.hasOperationsIn(name)) {
            throw new ValidationException("В категории «" + category.getName()
                    + "» есть операции, удалить её нельзя. Переименуйте категорию или снимите бюджет.");
        }
        wallet.removeCategory(name);
    }

    public BudgetResult setBudget(String login, String rawCategory, BigDecimal limit) {
        Wallet wallet = open(login);
        String name = Validation.category(rawCategory);
        BigDecimal value = Validation.requireBudget(limit);
        boolean created = !wallet.hasCategory(name);
        Category category = wallet.ensureCategory(name);
        category.setBudget(value);
        return new BudgetResult(category, created, alertService.afterBudgetChange(wallet, category.getName()));
    }

    public void removeBudget(String login, String rawCategory) {
        Wallet wallet = open(login);
        Category category = requireCategory(wallet, Validation.category(rawCategory));
        if (!category.hasBudget()) {
            throw new ValidationException("Для категории «" + category.getName() + "» бюджет не установлен.");
        }
        category.clearBudget();
    }

    public OperationResult transfer(String fromLogin, String rawRecipient, BigDecimal amount, String rawDescription) {
        if (rawRecipient == null || rawRecipient.isBlank()) {
            throw new ValidationException("Не указан получатель перевода.");
        }
        String recipient = rawRecipient.trim().toLowerCase(Locale.ROOT);
        if (recipient.equals(fromLogin)) {
            throw new ValidationException("Нельзя перевести деньги самому себе.");
        }
        if (!users.exists(recipient)) {
            throw new NotFoundException("Пользователь «" + recipient + "» не найден.");
        }
        BigDecimal value = Validation.requireAmount(amount);
        String note = Validation.description(rawDescription);
        Wallet sender = open(fromLogin);
        if (sender.balance().compareTo(value) < 0) {
            throw new ValidationException("Недостаточно средств: баланс " + Money.format(sender.balance())
                    + ", сумма перевода " + Money.format(value) + ".");
        }
        Wallet target = opened.containsKey(recipient)
                ? opened.get(recipient)
                : wallets.load(recipient).orElseGet(() -> new Wallet(recipient));
        String suffix = note.isEmpty() ? "" : ": " + note;
        target.addOperation(newOperation(OperationType.INCOME, TRANSFER_CATEGORY, value,
                "Перевод от " + fromLogin + suffix));
        wallets.save(target);
        boolean created = !sender.hasCategory(TRANSFER_CATEGORY);
        Operation outgoing = sender.addOperation(newOperation(OperationType.EXPENSE, TRANSFER_CATEGORY, value,
                "Перевод пользователю " + recipient + suffix));
        wallets.save(sender);
        return new OperationResult(outgoing, created, alertService.afterExpense(sender, outgoing.category()));
    }

    public List<Operation> history(String login, int limit) {
        if (limit < 1) {
            throw new ValidationException("Количество операций должно быть больше нуля.");
        }
        List<Operation> all = open(login).getOperations();
        return new ArrayList<>(all.subList(Math.max(0, all.size() - limit), all.size()));
    }

    public List<Alert> alerts(String login) {
        return alertService.overview(open(login));
    }

    public WalletSnapshot snapshot(String login) {
        return WalletSnapshot.of(open(login));
    }

    public ImportResult importSnapshot(String login, WalletSnapshot snapshot) {
        Wallet wallet = open(login);
        for (WalletSnapshot.CategoryState state : snapshot.categories()) {
            Validation.category(state.name());
            if (state.budget() != null) {
                Validation.requireBudget(state.budget());
            }
        }
        for (Operation operation : snapshot.operations()) {
            Validation.category(operation.category());
            Validation.requireAmount(operation.amount());
            Validation.description(operation.description());
        }
        return snapshot.mergeInto(wallet);
    }

    private Category requireCategory(Wallet wallet, String name) {
        return wallet.findCategory(name)
                .orElseThrow(() -> new NotFoundException("Категория «" + name + "» не найдена. "
                        + "Список категорий: команда categories."));
    }

    private Operation newOperation(OperationType type, String category, BigDecimal amount, String description) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        return new Operation(UUID.randomUUID(), type, category, amount, now, description);
    }
}
