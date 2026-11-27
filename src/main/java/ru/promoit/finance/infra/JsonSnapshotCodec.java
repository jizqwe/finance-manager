package ru.promoit.finance.infra;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import ru.promoit.finance.core.model.WalletSnapshot;
import ru.promoit.finance.core.port.SnapshotCodec;
import ru.promoit.finance.domain.Operation;
import ru.promoit.finance.domain.OperationType;

public final class JsonSnapshotCodec implements SnapshotCodec {

    private static final int VERSION = 1;

    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    @Override
    public String format() {
        return "json";
    }

    @Override
    public void write(WalletSnapshot snapshot, Writer writer) throws IOException {
        SnapshotDto dto = new SnapshotDto();
        dto.version = VERSION;
        dto.owner = snapshot.owner();
        dto.categories = new ArrayList<>();
        for (WalletSnapshot.CategoryState state : snapshot.categories()) {
            CategoryDto category = new CategoryDto();
            category.name = state.name();
            category.budget = state.budget() == null ? null : state.budget().toPlainString();
            dto.categories.add(category);
        }
        dto.operations = new ArrayList<>();
        for (Operation operation : snapshot.operations()) {
            OperationDto op = new OperationDto();
            op.id = operation.id().toString();
            op.type = operation.type().name();
            op.category = operation.category();
            op.amount = operation.amount().toPlainString();
            op.timestamp = operation.timestamp().toString();
            op.description = operation.description();
            dto.operations.add(op);
        }
        gson.toJson(dto, writer);
        writer.flush();
    }

    @Override
    public WalletSnapshot read(Reader reader) throws IOException {
        SnapshotDto dto;
        try {
            dto = gson.fromJson(reader, SnapshotDto.class);
        } catch (JsonParseException e) {
            throw new IOException("Некорректный JSON: " + e.getMessage(), e);
        }
        if (dto == null) {
            throw new IOException("Файл пуст.");
        }
        try {
            List<WalletSnapshot.CategoryState> categories = new ArrayList<>();
            if (dto.categories != null) {
                for (CategoryDto category : dto.categories) {
                    BigDecimal budget = category.budget == null ? null : new BigDecimal(category.budget);
                    categories.add(new WalletSnapshot.CategoryState(require(category.name, "name"), budget));
                }
            }
            List<Operation> operations = new ArrayList<>();
            if (dto.operations != null) {
                for (OperationDto op : dto.operations) {
                    operations.add(new Operation(
                            op.id == null ? UUID.randomUUID() : UUID.fromString(op.id),
                            OperationType.valueOf(require(op.type, "type")),
                            require(op.category, "category"),
                            new BigDecimal(require(op.amount, "amount")),
                            LocalDateTime.parse(require(op.timestamp, "timestamp")),
                            op.description));
                }
            }
            return new WalletSnapshot(dto.owner == null ? "" : dto.owner, categories, operations);
        } catch (IllegalArgumentException | NullPointerException | DateTimeParseException e) {
            throw new IOException("Некорректные данные в файле: " + e.getMessage(), e);
        }
    }

    private static String require(String value, String field) {
        if (value == null) {
            throw new IllegalArgumentException("отсутствует поле " + field);
        }
        return value;
    }

    private static final class SnapshotDto {
        private int version;
        private String owner;
        private List<CategoryDto> categories;
        private List<OperationDto> operations;
    }

    private static final class CategoryDto {
        private String name;
        private String budget;
    }

    private static final class OperationDto {
        private String id;
        private String type;
        private String category;
        private String amount;
        private String timestamp;
        private String description;
    }
}
