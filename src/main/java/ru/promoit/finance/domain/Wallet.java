package ru.promoit.finance.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class Wallet {

    private final String owner;
    private final List<Operation> operations = new ArrayList<>();
    private final Map<String, Category> categories = new LinkedHashMap<>();

    public Wallet(String owner) {
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    public static String key(String categoryName) {
        return categoryName.trim().toLowerCase(Locale.ROOT);
    }

    public String getOwner() {
        return owner;
    }

    public List<Operation> getOperations() {
        return Collections.unmodifiableList(operations);
    }

    public Collection<Category> getCategories() {
        return Collections.unmodifiableCollection(categories.values());
    }

    public Optional<Category> findCategory(String name) {
        return Optional.ofNullable(categories.get(key(name)));
    }

    public boolean hasCategory(String name) {
        return categories.containsKey(key(name));
    }

    public Category ensureCategory(String name) {
        return categories.computeIfAbsent(key(name), k -> new Category(name.trim()));
    }

    public Category addCategory(String name) {
        if (hasCategory(name)) {
            throw new IllegalStateException("category already exists: " + name);
        }
        return ensureCategory(name);
    }

    public void renameCategory(String oldName, String newName) {
        Category category = findCategory(oldName)
                .orElseThrow(() -> new IllegalStateException("category not found: " + oldName));
        String newKey = key(newName);
        if (!newKey.equals(key(oldName)) && categories.containsKey(newKey)) {
            throw new IllegalStateException("category already exists: " + newName);
        }
        String previous = category.getName();
        categories.remove(key(oldName));
        category.rename(newName.trim());
        categories.put(newKey, category);
        operations.replaceAll(op -> op.category().equals(previous) ? op.withCategory(category.getName()) : op);
    }

    public void removeCategory(String name) {
        if (categories.remove(key(name)) == null) {
            throw new IllegalStateException("category not found: " + name);
        }
    }

    public boolean hasOperationsIn(String categoryName) {
        String target = key(categoryName);
        return operations.stream().anyMatch(op -> key(op.category()).equals(target));
    }

    public boolean containsOperation(Operation operation) {
        return operations.stream().anyMatch(op -> op.id().equals(operation.id()));
    }

    public Operation addOperation(Operation operation) {
        Category category = ensureCategory(operation.category());
        Operation stored = operation.category().equals(category.getName())
                ? operation
                : operation.withCategory(category.getName());
        operations.add(stored);
        return stored;
    }

    public BigDecimal totalIncome() {
        return sum(Operation::isIncome);
    }

    public BigDecimal totalExpense() {
        return sum(Operation::isExpense);
    }

    public BigDecimal balance() {
        return totalIncome().subtract(totalExpense());
    }

    public BigDecimal spentIn(String categoryName) {
        String target = key(categoryName);
        return sum(op -> op.isExpense() && key(op.category()).equals(target));
    }

    public BigDecimal sum(Predicate<Operation> filter) {
        return operations.stream()
                .filter(filter)
                .map(Operation::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
