package ru.promoit.finance.infra;

import java.io.BufferedReader;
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

public final class CsvSnapshotCodec implements SnapshotCodec {

    static final String HEADER = "record,type,category,amount,timestamp,description,id";
    private static final String OPERATION = "OPERATION";
    private static final String CATEGORY = "CATEGORY";

    @Override
    public String format() {
        return "csv";
    }

    @Override
    public void write(WalletSnapshot snapshot, Writer writer) throws IOException {
        writer.write(HEADER);
        writer.write('\n');
        for (WalletSnapshot.CategoryState state : snapshot.categories()) {
            String budget = state.budget() == null ? "" : state.budget().toPlainString();
            writeRow(writer, CATEGORY, "", state.name(), budget, "", "", "");
        }
        for (Operation op : snapshot.operations()) {
            writeRow(writer, OPERATION, op.type().name(), op.category(), op.amount().toPlainString(),
                    op.timestamp().toString(), op.description(), op.id().toString());
        }
        writer.flush();
    }

    @Override
    public WalletSnapshot read(Reader reader) throws IOException {
        BufferedReader lines = new BufferedReader(reader);
        String header = lines.readLine();
        if (header == null || !header.replace("﻿", "").trim().equals(HEADER)) {
            throw new IOException("Неверный заголовок CSV. Ожидается: " + HEADER);
        }
        List<WalletSnapshot.CategoryState> categories = new ArrayList<>();
        List<Operation> operations = new ArrayList<>();
        String line;
        int number = 1;
        while ((line = lines.readLine()) != null) {
            number++;
            if (line.isBlank()) {
                continue;
            }
            List<String> cells = parseLine(line, number);
            if (cells.size() != 7) {
                throw new IOException("Строка " + number + ": ожидается 7 колонок, найдено " + cells.size());
            }
            try {
                if (CATEGORY.equals(cells.get(0))) {
                    BigDecimal budget = cells.get(3).isEmpty() ? null : new BigDecimal(cells.get(3));
                    categories.add(new WalletSnapshot.CategoryState(cells.get(2), budget));
                } else if (OPERATION.equals(cells.get(0))) {
                    operations.add(new Operation(
                            cells.get(6).isEmpty() ? UUID.randomUUID() : UUID.fromString(cells.get(6)),
                            OperationType.valueOf(cells.get(1)),
                            cells.get(2),
                            new BigDecimal(cells.get(3)),
                            LocalDateTime.parse(cells.get(4)),
                            cells.get(5)));
                } else {
                    throw new IllegalArgumentException("неизвестный тип записи " + cells.get(0));
                }
            } catch (IllegalArgumentException | DateTimeParseException e) {
                throw new IOException("Строка " + number + ": " + e.getMessage(), e);
            }
        }
        return new WalletSnapshot("", categories, operations);
    }

    private static void writeRow(Writer writer, String... cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(escape(cells[i]));
        }
        writer.write('\n');
    }

    static String escape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    static List<String> parseLine(String line, int number) throws IOException {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (quoted) {
            throw new IOException("Строка " + number + ": незакрытая кавычка");
        }
        cells.add(current.toString());
        return cells;
    }
}
