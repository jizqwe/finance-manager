package ru.promoit.finance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import ru.promoit.finance.core.exception.AuthException;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.domain.User;
import ru.promoit.finance.infra.InMemoryUserRepository;

class AuthServiceTest {

    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final AuthService auth = new AuthService(users, new PasswordHasher(1000));

    @Test
    void registersAndLogsInSeveralUsers() {
        auth.register("anna", "secret1");
        auth.register("ivan", "qwerty");
        assertEquals("anna", auth.login("ANNA", "secret1").login());
        assertEquals("ivan", auth.login("ivan", "qwerty").login());
    }

    @Test
    void storesOnlySaltedHash() {
        User first = auth.register("anna", "secret1");
        User second = auth.register("boris", "secret1");
        assertFalse(first.passwordHash().contains("secret1"));
        assertNotEquals(first.passwordHash(), second.passwordHash());
    }

    @Test
    void rejectsWrongPasswordAndUnknownUser() {
        auth.register("anna", "secret1");
        assertThrows(AuthException.class, () -> auth.login("anna", "wrong"));
        assertThrows(AuthException.class, () -> auth.login("nobody", "secret1"));
        assertThrows(AuthException.class, () -> auth.login("", ""));
    }

    @Test
    void rejectsDuplicateLogin() {
        auth.register("anna", "secret1");
        assertThrows(ValidationException.class, () -> auth.register("Anna", "other1"));
        assertTrue(auth.exists("anna"));
    }
}
