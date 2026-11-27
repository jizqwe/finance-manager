package ru.promoit.finance.core.port;

import java.util.Optional;
import ru.promoit.finance.domain.Wallet;

public interface WalletRepository {

    Optional<Wallet> load(String login);

    void save(Wallet wallet);
}
