package ru.promoit.finance.support;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import ru.promoit.finance.core.AlertService;
import ru.promoit.finance.core.AuthService;
import ru.promoit.finance.core.PasswordHasher;
import ru.promoit.finance.core.ReportService;
import ru.promoit.finance.core.WalletService;
import ru.promoit.finance.infra.FileUserRepository;
import ru.promoit.finance.infra.FileWalletRepository;
import ru.promoit.finance.infra.JsonSnapshotCodec;

public final class TestEnv {

    public final MutableClock clock = new MutableClock(Instant.parse("2026-03-15T10:00:00Z"));
    public final FileUserRepository users;
    public final FileWalletRepository walletRepository;
    public final AuthService auth;
    public final WalletService wallets;
    public final ReportService reports = new ReportService();

    public TestEnv(Path dataDir) {
        users = new FileUserRepository(dataDir.resolve("users.json"));
        walletRepository = new FileWalletRepository(dataDir.resolve("wallets"), new JsonSnapshotCodec());
        auth = new AuthService(users, new PasswordHasher(1000));
        wallets = new WalletService(walletRepository, users, new AlertService(80), clock);
    }

    public static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    public static final class MutableClock extends Clock {

        private Instant now;

        public MutableClock(Instant now) {
            this.now = now;
        }

        public void set(Instant instant) {
            now = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
