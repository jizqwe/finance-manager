package ru.promoit.finance.infra;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import ru.promoit.finance.core.exception.StorageException;
import ru.promoit.finance.core.exception.ValidationException;
import ru.promoit.finance.core.model.WalletSnapshot;
import ru.promoit.finance.core.port.SnapshotCodec;

public final class SnapshotFiles {

    private final Map<String, SnapshotCodec> codecs;

    public SnapshotFiles(SnapshotCodec... codecs) {
        this.codecs = Arrays.stream(codecs).collect(Collectors.toMap(SnapshotCodec::format, c -> c));
    }

    public void export(WalletSnapshot snapshot, String format, Path file) {
        SnapshotCodec codec = codec(format);
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                codec.write(snapshot, writer);
            }
        } catch (IOException e) {
            throw new StorageException("Не удалось записать файл " + file + ": " + e.getMessage(), e);
        }
    }

    public WalletSnapshot read(String format, Path file) {
        SnapshotCodec codec = codec(format);
        if (!Files.isRegularFile(file)) {
            throw new ValidationException("Файл не найден: " + file);
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return codec.read(reader);
        } catch (IOException e) {
            throw new StorageException("Не удалось прочитать " + file + ": " + e.getMessage(), e);
        }
    }

    public void writeText(String text, Path file) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Не удалось записать файл " + file + ": " + e.getMessage(), e);
        }
    }

    private SnapshotCodec codec(String format) {
        SnapshotCodec codec = format == null ? null : codecs.get(format.toLowerCase(Locale.ROOT));
        if (codec == null) {
            throw new ValidationException("Неизвестный формат «" + format + "». Доступно: " + codecs.keySet());
        }
        return codec;
    }
}
