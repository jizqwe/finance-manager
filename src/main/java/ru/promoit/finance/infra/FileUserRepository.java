package ru.promoit.finance.infra;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ru.promoit.finance.core.exception.StorageException;
import ru.promoit.finance.core.port.UserRepository;
import ru.promoit.finance.domain.User;

public final class FileUserRepository implements UserRepository {

    private static final Type LIST_TYPE = new TypeToken<List<UserDto>>() { }.getType();

    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, User> users = new LinkedHashMap<>();

    public FileUserRepository(Path file) {
        this.file = file;
        load();
    }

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
        persist();
    }

    private void load() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<UserDto> list = gson.fromJson(reader, LIST_TYPE);
            if (list != null) {
                for (UserDto dto : list) {
                    users.put(dto.login, new User(dto.login, dto.salt, dto.hash));
                }
            }
        } catch (IOException | JsonParseException | NullPointerException e) {
            throw new StorageException("Не удалось прочитать файл пользователей " + file + ": " + e.getMessage(), e);
        }
    }

    private void persist() {
        List<UserDto> list = new ArrayList<>();
        for (User user : users.values()) {
            UserDto dto = new UserDto();
            dto.login = user.login();
            dto.salt = user.salt();
            dto.hash = user.passwordHash();
            list.add(dto);
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            Path temp = Files.createTempFile(parent, "users", ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                gson.toJson(list, LIST_TYPE, writer);
            }
            FileWalletRepository.move(temp, file);
        } catch (IOException e) {
            throw new StorageException("Не удалось сохранить файл пользователей " + file + ": " + e.getMessage(), e);
        }
    }

    private static final class UserDto {
        private String login;
        private String salt;
        private String hash;
    }
}
