package ru.promoit.finance.core.port;

import java.util.Optional;
import ru.promoit.finance.domain.User;

public interface UserRepository {

    Optional<User> find(String login);

    boolean exists(String login);

    void save(User user);
}
