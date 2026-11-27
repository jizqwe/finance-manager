package ru.promoit.finance.core.model;

import java.util.List;
import ru.promoit.finance.domain.Operation;

public record OperationResult(Operation operation, boolean categoryCreated, List<Alert> alerts) {

    public OperationResult {
        alerts = List.copyOf(alerts);
    }
}
