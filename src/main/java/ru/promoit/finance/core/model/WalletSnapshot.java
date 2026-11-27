package ru.promoit.finance.core.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import ru.promoit.finance.domain.Category;
import ru.promoit.finance.domain.Operation;
import ru.promoit.finance.domain.Wallet;

public record WalletSnapshot(String owner, List<CategoryState> categories, List<Operation> operations) {

    public WalletSnapshot {
        Objects.requireNonNull(owner, "owner");
        categories = List.copyOf(categories);
        operations = List.copyOf(operations);
    }

    public static WalletSnapshot of(Wallet wallet) {
        List<CategoryState> states = wallet.getCategories().stream()
                .map(c -> new CategoryState(c.getName(), c.getBudget().orElse(null)))
                .toList();
        return new WalletSnapshot(wallet.getOwner(), states, wallet.getOperations());
    }

    public Wallet toWallet(String login) {
        Wallet wallet = new Wallet(login);
        mergeInto(wallet);
        return wallet;
    }

    public ImportResult mergeInto(Wallet wallet) {
        int categoriesAdded = 0;
        int budgetsSet = 0;
        for (CategoryState state : categories) {
            if (!wallet.hasCategory(state.name())) {
                categoriesAdded++;
            }
            Category category = wallet.ensureCategory(state.name());
            if (state.budget() != null) {
                category.setBudget(state.budget());
                budgetsSet++;
            }
        }
        int operationsAdded = 0;
        int skipped = 0;
        for (Operation operation : operations) {
            if (wallet.containsOperation(operation)) {
                skipped++;
                continue;
            }
            if (!wallet.hasCategory(operation.category())) {
                categoriesAdded++;
            }
            wallet.addOperation(operation);
            operationsAdded++;
        }
        return new ImportResult(operationsAdded, skipped, categoriesAdded, budgetsSet);
    }

    public record CategoryState(String name, BigDecimal budget) {

        public CategoryState {
            Objects.requireNonNull(name, "name");
        }
    }
}
