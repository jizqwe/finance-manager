package ru.promoit.finance.core;

import java.util.Locale;
import java.util.Objects;
import ru.promoit.finance.core.exception.AuthException;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.core.port.UserRepository;
import ru.promoit.finance.domain.User;

public final class AuthService {

    private final UserRepository users;
    private final PasswordHasher hasher;

    public AuthService(UserRepository users, PasswordHasher hasher) {
        this.users = Objects.requireNonNull(users, "users");
        this.hasher = Objects.requireNonNull(hasher, "hasher");
    }

    public User register(String rawLogin, String rawPassword) {
        String login = Validation.login(rawLogin);
        String password = Validation.password(rawPassword);
        if (users.exists(login)) {
            throw new ValidationException("Пользователь «" + login + "» уже существует.");
        }
        PasswordHasher.Hash hash = hasher.hash(password);
        User user = new User(login, hash.salt(), hash.value());
        users.save(user);
        return user;
    }

    public User login(String rawLogin, String rawPassword) {
        if (rawLogin == null || rawLogin.isBlank() || rawPassword == null || rawPassword.isEmpty()) {
            throw new AuthException("Укажите логин и пароль.");
        }
        String login = rawLogin.trim().toLowerCase(Locale.ROOT);
        User user = users.find(login).orElseThrow(() -> new AuthException("Неверный логин или пароль."));
        if (!hasher.verify(rawPassword, user.salt(), user.passwordHash())) {
            throw new AuthException("Неверный логин или пароль.");
        }
        return user;
    }

    public boolean exists(String login) {
        return login != null && users.exists(login.trim().toLowerCase(Locale.ROOT));
    }
}
