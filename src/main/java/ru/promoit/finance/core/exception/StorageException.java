package ru.promoit.finance.core.exception;

public class StorageException extends FinanceException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }

    public StorageException(String message) {
        super(message);
    }
}
