package ru.promoit.finance.infra;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import ru.promoit.finance.core.port.UserRepository;
import ru.promoit.finance.domain.User;

public final class InMemoryUserRepository implements UserRepository {

    private final Map<String, User> users = new ConcurrentHashMap<>();

    @Override
    public Optional<User> find(String login) {
        return Optional.ofNullable(users.get(login));
    }

    @Override
    public boolean exists(String login) {
        return users.containsKey(login);
    }

    @Override
    public void save(User user) {
        users.put(user.login(), user);
    }
}
