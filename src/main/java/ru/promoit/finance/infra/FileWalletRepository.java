package ru.promoit.finance.infra;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;
import ru.promoit.finance.core.exception.StorageException;
import ru.promoit.finance.core.model.WalletSnapshot;
import ru.promoit.finance.core.port.SnapshotCodec;
import ru.promoit.finance.core.port.WalletRepository;
import ru.promoit.finance.domain.Wallet;

public final class FileWalletRepository implements WalletRepository {

    private final Path directory;
    private final SnapshotCodec codec;

    public FileWalletRepository(Path directory, SnapshotCodec codec) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    public Path fileFor(String login) {
        return directory.resolve(login + "." + codec.format());
    }

    @Override
    public Optional<Wallet> load(String login) {
        Path file = fileFor(login);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return Optional.of(codec.read(reader).toWallet(login));
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            throw new StorageException("Не удалось загрузить кошелёк из " + file + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void save(Wallet wallet) {
        Path file = fileFor(wallet.getOwner());
        try {
            Files.createDirectories(directory);
            Path temp = Files.createTempFile(directory, wallet.getOwner(), ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                codec.write(WalletSnapshot.of(wallet), writer);
            }
            move(temp, file);
        } catch (IOException e) {
            throw new StorageException("Не удалось сохранить кошелёк в " + file + ": " + e.getMessage(), e);
        }
    }

    static void move(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
