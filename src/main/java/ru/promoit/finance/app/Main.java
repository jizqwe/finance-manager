package ru.promoit.finance.app;

import java.io.BufferedReader;
import java.io.Console;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.time.Clock;
import ru.promoit.finance.core.AlertService;
import ru.promoit.finance.core.AuthService;
import ru.promoit.finance.core.PasswordHasher;
import ru.promoit.finance.core.ReportService;
import ru.promoit.finance.core.WalletService;
import ru.promoit.finance.core.exception.FinanceException;
import ru.promoit.finance.infra.AppConfig;
import ru.promoit.finance.infra.CsvSnapshotCodec;
import ru.promoit.finance.infra.FileUserRepository;
import ru.promoit.finance.infra.FileWalletRepository;
import ru.promoit.finance.infra.JsonSnapshotCodec;
import ru.promoit.finance.infra.SnapshotFiles;
import ru.promoit.finance.ui.ConsoleApp;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Charset charset = consoleCharset();
        PrintStream out = new PrintStream(System.out, true, charset);
        ConsoleApp app;
        try {
            AppConfig config = AppConfig.load(Path.of(args.length > 0 ? args[0] : "finance.properties"));
            app = createApp(config, new BufferedReader(new InputStreamReader(System.in, charset)), out);
        } catch (IllegalArgumentException | FinanceException e) {
            System.err.println("Ошибка запуска: " + e.getMessage());
            System.exit(1);
            return;
        }
        ConsoleApp running = app;
        Runtime.getRuntime().addShutdownHook(new Thread(running::shutdown, "save-on-exit"));
        app.run();
    }

    public static ConsoleApp createApp(AppConfig config, BufferedReader in, PrintStream out) {
        Path dataDir = config.dataDirectory();
        JsonSnapshotCodec json = new JsonSnapshotCodec();
        FileUserRepository users = new FileUserRepository(dataDir.resolve("users.json"));
        FileWalletRepository walletRepository = new FileWalletRepository(dataDir.resolve("wallets"), json);
        AuthService auth = new AuthService(users, new PasswordHasher(config.passwordIterations()));
        WalletService wallets = new WalletService(walletRepository, users,
                new AlertService(config.budgetWarningPercent()), Clock.systemDefaultZone());
        SnapshotFiles files = new SnapshotFiles(json, new CsvSnapshotCodec());
        return new ConsoleApp(auth, wallets, new ReportService(), files, in, out);
    }

    private static Charset consoleCharset() {
        Console console = System.console();
        return console != null ? console.charset() : Charset.defaultCharset();
    }
}
