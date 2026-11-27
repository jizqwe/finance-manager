package ru.promoit.finance.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import ru.promoit.finance.core.AuthService;
import ru.promoit.finance.core.Money;
import ru.promoit.finance.core.ReportService;
import ru.promoit.finance.core.Validation;
import ru.promoit.finance.core.WalletService;
import ru.promoit.finance.core.exception.FinanceException;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.core.model.Alert;
import ru.promoit.finance.core.model.BudgetResult;
import ru.promoit.finance.core.model.ImportResult;
import ru.promoit.finance.core.model.OperationResult;
import ru.promoit.finance.core.model.StatsQuery;
import ru.promoit.finance.domain.Category;
import ru.promoit.finance.domain.OperationType;
import ru.promoit.finance.domain.User;
import ru.promoit.finance.domain.Wallet;
import ru.promoit.finance.infra.SnapshotFiles;

public final class ConsoleApp {

    private static final Set<String> FILE_OPTION = Set.of("file");
    private static final Set<String> STATS_OPTIONS = Set.of("categories", "from", "to", "file");

    private final AuthService auth;
    private final WalletService wallets;
    private final ReportService reports;
    private final SnapshotFiles files;
    private final ReportFormatter formatter = new ReportFormatter();
    private final BufferedReader in;
    private final PrintStream out;
    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final Map<String, String> aliases = Map.of(
            "quit", "exit",
            "?", "help",
            "add-income", "income",
            "add-expense", "expense",
            "report", "summary");
    private String currentUser;
    private volatile boolean running;

    public ConsoleApp(AuthService auth, WalletService wallets, ReportService reports, SnapshotFiles files,
                      BufferedReader in, PrintStream out) {
        this.auth = Objects.requireNonNull(auth, "auth");
        this.wallets = Objects.requireNonNull(wallets, "wallets");
        this.reports = Objects.requireNonNull(reports, "reports");
        this.files = Objects.requireNonNull(files, "files");
        this.in = Objects.requireNonNull(in, "in");
        this.out = Objects.requireNonNull(out, "out");
        registerCommands();
    }

    public void run() {
        running = true;
        out.println("Система управления личными финансами. Введите help, чтобы увидеть команды.");
        out.println("Начните с register <логин> <пароль> или login <логин> <пароль>.");
        while (running) {
            out.print(currentUser == null ? "> " : currentUser + "> ");
            out.flush();
            String line = readLine();
            if (line == null) {
                break;
            }
            execute(line);
        }
        shutdown();
        out.println("До свидания!");
    }

    public void execute(String line) {
        try {
            CommandLine cmd = CommandLine.parse(line);
            if (cmd.command().isEmpty()) {
                return;
            }
            String name = aliases.getOrDefault(cmd.command(), cmd.command());
            Command command = commands.get(name);
            if (command == null) {
                out.println("Неизвестная команда «" + cmd.command() + "». Введите help для списка команд.");
                return;
            }
            if (command.requiresLogin() && currentUser == null) {
                out.println("Сначала войдите: login <логин> <пароль> (или зарегистрируйтесь: register).");
                return;
            }
            command.handler().handle(cmd);
        } catch (FinanceException e) {
            out.println("Ошибка: " + e.getMessage());
        } catch (RuntimeException e) {
            out.println("Непредвиденная ошибка: " + e.getMessage());
        }
    }

    public synchronized void shutdown() {
        if (currentUser != null) {
            try {
                wallets.close(currentUser);
                out.println("Данные кошелька «" + currentUser + "» сохранены.");
            } catch (FinanceException e) {
                out.println("Ошибка сохранения: " + e.getMessage());
            }
            currentUser = null;
        }
        running = false;
    }

    public String currentUser() {
        return currentUser;
    }

    private void registerCommands() {
        add("help", "", "справка по командам", false, cmd -> printHelp());
        add("register", "<логин> <пароль>", "регистрация нового пользователя", false, this::register);
        add("login", "<логин> <пароль>", "вход; кошелёк загружается из файла", false, this::login);
        add("logout", "", "выход из аккаунта с сохранением кошелька", true, cmd -> logout());
        add("whoami", "", "текущий пользователь", false, cmd -> whoami());
        add("income", "<сумма> <категория> [описание]", "добавить доход", true,
                cmd -> addOperation(cmd, OperationType.INCOME));
        add("expense", "<сумма> <категория> [описание]", "добавить расход", true,
                cmd -> addOperation(cmd, OperationType.EXPENSE));
        add("transfer", "<логин> <сумма> [описание]", "перевод другому пользователю", true, this::transfer);
        add("balance", "", "текущий баланс, доходы и расходы", true, cmd -> balance());
        add("summary", "[--file путь]", "полный отчёт: доходы, расходы, бюджеты", true, this::summary);
        add("stats", "[--categories \"A,B\"] [--from ГГГГ-ММ-ДД] [--to ГГГГ-ММ-ДД] [--file путь]",
                "подсчёт по выбранным категориям и периоду", true, this::stats);
        add("history", "[N]", "последние N операций (по умолчанию 20)", true, this::history);
        add("categories", "", "список категорий с бюджетами", true, cmd -> out.print(formatter.categories(wallet())));
        add("category", "add|rename|delete ...", "управление категориями", true, this::category);
        add("budget", "set|remove ...", "управление бюджетами", true, this::budget);
        add("budgets", "[--file путь]", "состояние бюджетов и оставшиеся лимиты", true, this::budgets);
        add("alerts", "", "текущие предупреждения по бюджетам и балансу", true, cmd -> alerts());
        add("export", "<json|csv> <путь>", "выгрузить кошелёк в файл", true, this::exportWallet);
        add("import", "<json|csv> <путь>", "загрузить операции и бюджеты из файла", true, this::importWallet);
        add("save", "", "сохранить кошелёк сейчас", true, cmd -> save());
        add("exit", "", "выход с сохранением данных", false, cmd -> running = false);
    }

    private void add(String name, String usage, String description, boolean requiresLogin, Handler handler) {
        commands.put(name, new Command(name, usage, description, requiresLogin, handler));
    }

    private void printHelp() {
        out.println("Команды:");
        for (Command command : commands.values()) {
            String signature = command.usage().isEmpty() ? command.name() : command.name() + " " + command.usage();
            out.printf("  %-58s %s%n", signature, command.description());
        }
        out.println();
        out.println("Подкоманды:");
        out.println("  category add <название> | category rename <старое> <новое> | category delete <название>");
        out.println("  budget set <категория> <сумма> | budget remove <категория>");
        out.println();
        out.println("Примеры:");
        out.println("  register anna secret1");
        out.println("  income 20000 Зарплата аванс");
        out.println("  expense 3000 \"Коммунальные услуги\" квартплата за май");
        out.println("  budget set Еда 4000");
        out.println("  stats --categories \"Еда,Такси\" --from 2026-01-01 --to 2026-12-31");
        out.println("  summary --file report.txt");
        out.println("  transfer ivan 1500 за обед");
        out.println("  export csv backup.csv");
        out.println("Названия с пробелами берите в кавычки. Дробная часть суммы — через точку или запятую.");
    }

    private void register(CommandLine cmd) {
        cmd.requireMaxArgs(2, "register <логин> <пароль>");
        if (currentUser != null) {
            throw new ValidationException("Сначала выйдите из аккаунта командой logout.");
        }
        User user = auth.register(cmd.arg(0, "register <логин> <пароль>"), cmd.arg(1, "register <логин> <пароль>"));
        startSession(user.login());
        out.println("Пользователь «" + user.login() + "» зарегистрирован, вход выполнен.");
    }

    private void login(CommandLine cmd) {
        cmd.requireMaxArgs(2, "login <логин> <пароль>");
        if (currentUser != null) {
            throw new ValidationException("Вы уже вошли как «" + currentUser + "». Сначала выполните logout.");
        }
        User user = auth.login(cmd.arg(0, "login <логин> <пароль>"), cmd.arg(1, "login <логин> <пароль>"));
        startSession(user.login());
        Wallet wallet = wallet();
        out.println("Добро пожаловать, " + user.login() + "! Загружено операций: " + wallet.getOperations().size()
                + ", баланс: " + Money.format(wallet.balance()));
        printAlerts(wallets.alerts(currentUser));
    }

    private void startSession(String login) {
        wallets.open(login);
        currentUser = login;
    }

    private void logout() {
        String login = currentUser;
        wallets.close(login);
        currentUser = null;
        out.println("Кошелёк сохранён. Вы вышли из аккаунта «" + login + "».");
    }

    private void whoami() {
        out.println(currentUser == null ? "Вы не вошли в систему." : "Вы вошли как: " + currentUser);
    }

    private void addOperation(CommandLine cmd, OperationType type) {
        String usage = (type == OperationType.INCOME ? "income" : "expense") + " <сумма> <категория> [описание]";
        BigDecimal amount = Validation.parseAmount(cmd.arg(0, usage));
        String category = cmd.arg(1, usage);
        OperationResult result = wallets.addOperation(currentUser, type, amount, category, cmd.rest(2));
        if (result.categoryCreated()) {
            out.println("Создана новая категория «" + result.operation().category() + "».");
        }
        out.println(type.title() + " " + Money.format(result.operation().amount()) + " в категории «"
                + result.operation().category() + "» добавлен. Баланс: " + Money.format(wallet().balance()));
        printAlerts(result.alerts());
    }

    private void transfer(CommandLine cmd) {
        String usage = "transfer <логин> <сумма> [описание]";
        BigDecimal amount = Validation.parseAmount(cmd.arg(1, usage));
        OperationResult result = wallets.transfer(currentUser, cmd.arg(0, usage), amount, cmd.rest(2));
        out.println("Перевод выполнен: " + result.operation().description() + ", сумма "
                + Money.format(result.operation().amount()) + ". Баланс: " + Money.format(wallet().balance()));
        printAlerts(result.alerts());
    }

    private void balance() {
        Wallet wallet = wallet();
        out.println("Доходы:  " + Money.format(wallet.totalIncome()));
        out.println("Расходы: " + Money.format(wallet.totalExpense()));
        out.println("Баланс:  " + Money.format(wallet.balance()));
    }

    private void summary(CommandLine cmd) {
        cmd.requireOptions(FILE_OPTION);
        cmd.requireMaxArgs(0, "summary [--file путь]");
        output(formatter.summary(currentUser, reports.summary(wallet())), cmd);
        printAlerts(wallets.alerts(currentUser));
    }

    private void budgets(CommandLine cmd) {
        cmd.requireOptions(FILE_OPTION);
        cmd.requireMaxArgs(0, "budgets [--file путь]");
        output("Бюджет по категориям:" + System.lineSeparator() + formatter.budgets(reports.budgets(wallet())), cmd);
    }

    private void stats(CommandLine cmd) {
        cmd.requireOptions(STATS_OPTIONS);
        cmd.requireMaxArgs(0, "stats [--categories \"A,B\"] [--from ГГГГ-ММ-ДД] [--to ГГГГ-ММ-ДД]");
        List<String> categories = cmd.option("categories")
                .map(value -> Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList())
                .orElse(List.of());
        if (cmd.option("categories").isPresent() && categories.isEmpty()) {
            throw new ValidationException("Список категорий пуст. Пример: --categories \"Еда,Такси\"");
        }
        LocalDate from = cmd.option("from").map(Validation::date).orElse(null);
        LocalDate to = cmd.option("to").map(Validation::date).orElse(null);
        var result = reports.stats(wallet(), new StatsQuery(categories, from, to));
        for (String unknown : result.unknownCategories()) {
            out.println("[!] Категория «" + unknown + "» не найдена и не учтена в подсчёте.");
        }
        if (!categories.isEmpty() && result.unknownCategories().size() == categories.size()) {
            out.println("Ни одна из указанных категорий не найдена. Список категорий: команда categories.");
            return;
        }
        output(formatter.stats(result), cmd);
    }

    private void history(CommandLine cmd) {
        cmd.requireMaxArgs(1, "history [N]");
        int limit = 20;
        if (!cmd.positional().isEmpty()) {
            try {
                limit = Integer.parseInt(cmd.positional().get(0));
            } catch (NumberFormatException e) {
                throw new ValidationException("Ожидалось целое число операций, получено: " + cmd.positional().get(0));
            }
        }
        out.print(formatter.history(wallets.history(currentUser, limit)));
    }

    private void category(CommandLine cmd) {
        String usage = "category add|rename|delete <название> [новое название]";
        String action = cmd.arg(0, usage).toLowerCase(Locale.ROOT);
        switch (action) {
            case "add" -> {
                cmd.requireMaxArgs(2, "category add <название>");
                Category category = wallets.addCategory(currentUser, cmd.arg(1, "category add <название>"));
                out.println("Категория «" + category.getName() + "» создана.");
            }
            case "rename" -> {
                cmd.requireMaxArgs(3, "category rename <старое> <новое>");
                Category category = wallets.renameCategory(currentUser,
                        cmd.arg(1, "category rename <старое> <новое>"), cmd.arg(2, "category rename <старое> <новое>"));
                out.println("Категория переименована в «" + category.getName() + "».");
            }
            case "delete" -> {
                cmd.requireMaxArgs(2, "category delete <название>");
                wallets.deleteCategory(currentUser, cmd.arg(1, "category delete <название>"));
                out.println("Категория удалена.");
            }
            default -> throw new ValidationException("Неизвестное действие «" + action + "». Использование: " + usage);
        }
    }

    private void budget(CommandLine cmd) {
        String usage = "budget set <категория> <сумма> | budget remove <категория>";
        String action = cmd.arg(0, usage).toLowerCase(Locale.ROOT);
        switch (action) {
            case "set" -> {
                cmd.requireMaxArgs(3, "budget set <категория> <сумма>");
                BigDecimal limit = Validation.parseBudget(cmd.arg(2, "budget set <категория> <сумма>"));
                BudgetResult result = wallets.setBudget(currentUser, cmd.arg(1, usage), limit);
                if (result.categoryCreated()) {
                    out.println("Создана новая категория «" + result.category().getName() + "».");
                }
                out.println("Бюджет для «" + result.category().getName() + "» установлен: " + Money.format(limit)
                        + ". Уже потрачено: " + Money.format(wallet().spentIn(result.category().getName())));
                printAlerts(result.alerts());
            }
            case "remove" -> {
                cmd.requireMaxArgs(2, "budget remove <категория>");
                wallets.removeBudget(currentUser, cmd.arg(1, usage));
                out.println("Бюджет снят.");
            }
            default -> throw new ValidationException("Неизвестное действие «" + action + "». Использование: " + usage);
        }
    }

    private void alerts() {
        List<Alert> alerts = wallets.alerts(currentUser);
        if (alerts.isEmpty()) {
            out.println("Предупреждений нет: бюджеты в норме, расходы не превышают доходы.");
        }
        printAlerts(alerts);
    }

    private void exportWallet(CommandLine cmd) {
        String usage = "export <json|csv> <путь>";
        cmd.requireMaxArgs(2, usage);
        Path file = Path.of(cmd.arg(1, usage));
        files.export(wallets.snapshot(currentUser), cmd.arg(0, usage), file);
        out.println("Данные выгружены в " + file.toAbsolutePath());
    }

    private void importWallet(CommandLine cmd) {
        String usage = "import <json|csv> <путь>";
        cmd.requireMaxArgs(2, usage);
        var snapshot = files.read(cmd.arg(0, usage), Path.of(cmd.arg(1, usage)));
        ImportResult result = wallets.importSnapshot(currentUser, snapshot);
        out.println("Импорт завершён: операций добавлено " + result.operationsAdded() + ", пропущено дубликатов "
                + result.operationsSkipped() + ", новых категорий " + result.categoriesAdded()
                + ", бюджетов " + result.budgetsSet() + ".");
        printAlerts(wallets.alerts(currentUser));
    }

    private void save() {
        wallets.save(currentUser);
        out.println("Кошелёк сохранён.");
    }

    private void output(String text, CommandLine cmd) {
        var file = cmd.option("file");
        if (file.isPresent()) {
            Path path = Path.of(file.get());
            files.writeText(text, path);
            out.println("Отчёт сохранён в " + path.toAbsolutePath());
        } else {
            out.print(text);
        }
    }

    private void printAlerts(List<Alert> alerts) {
        alerts.forEach(alert -> out.println(formatter.alert(alert)));
    }

    private Wallet wallet() {
        return wallets.open(currentUser);
    }

    private String readLine() {
        try {
            return in.readLine();
        } catch (IOException e) {
            out.println("Ошибка чтения ввода: " + e.getMessage());
            return null;
        }
    }

    @FunctionalInterface
    private interface Handler {
        void handle(CommandLine cmd);
    }

    private record Command(String name, String usage, String description, boolean requiresLogin, Handler handler) {
    }
}
