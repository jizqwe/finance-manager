package ru.promoit.finance.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import ru.promoit.finance.core.model.WalletSnapshot;
import ru.promoit.finance.core.port.SnapshotCodec;
import ru.promoit.finance.domain.Operation;
import ru.promoit.finance.domain.OperationType;

class SnapshotCodecTest {

    private static WalletSnapshot sample() {
        Operation income = new Operation(UUID.randomUUID(), OperationType.INCOME, "Зарплата",
                new BigDecimal("60000.00"), LocalDateTime.of(2026, 3, 1, 9, 30), "за март, \"премия\"");
        Operation expense = new Operation(UUID.randomUUID(), OperationType.EXPENSE, "Коммунальные услуги",
                new BigDecimal("3000.50"), LocalDateTime.of(2026, 3, 2, 18, 0), "");
        return new WalletSnapshot("anna",
                List.of(new WalletSnapshot.CategoryState("Коммунальные услуги", new BigDecimal("2500.00")),
                        new WalletSnapshot.CategoryState("Зарплата", null)),
                List.of(income, expense));
    }

    private static SnapshotCodec codec(String format) {
        return "json".equals(format) ? new JsonSnapshotCodec() : new CsvSnapshotCodec();
    }

    @ParameterizedTest
    @ValueSource(strings = {"json", "csv"})
    void roundTripPreservesData(String format) throws IOException {
        SnapshotCodec codec = codec(format);
        WalletSnapshot original = sample();
        StringWriter writer = new StringWriter();
        codec.write(original, writer);
        WalletSnapshot restored = codec.read(new StringReader(writer.toString()));
        assertEquals(original.operations(), restored.operations());
        assertEquals(new BigDecimal("2500.00"), restored.categories().get(0).budget());
        assertNull(restored.categories().get(1).budget());
    }

    @Test
    void csvRejectsBrokenInput() {
        CsvSnapshotCodec csv = new CsvSnapshotCodec();
        assertThrows(IOException.class, () -> csv.read(new StringReader("wrong,header\n")));
        String badAmount = CsvSnapshotCodec.HEADER + "\nOPERATION,EXPENSE,Еда,abc,2026-01-01T10:00,,\n";
        assertThrows(IOException.class, () -> csv.read(new StringReader(badAmount)));
        String badQuote = CsvSnapshotCodec.HEADER + "\nOPERATION,EXPENSE,\"Еда,1,2026-01-01T10:00,,\n";
        assertThrows(IOException.class, () -> csv.read(new StringReader(badQuote)));
    }

    @Test
    void jsonRejectsBrokenInput() {
        JsonSnapshotCodec json = new JsonSnapshotCodec();
        assertThrows(IOException.class, () -> json.read(new StringReader("{not json")));
        assertThrows(IOException.class, () -> json.read(new StringReader(
                "{\"operations\":[{\"type\":\"EXPENSE\",\"category\":\"Еда\",\"amount\":\"-5\","
                        + "\"timestamp\":\"2026-01-01T10:00\"}]}")));
        assertThrows(IOException.class, () -> json.read(new StringReader("")));
    }

    @Test
    void csvEscapesSpecialCharacters() throws IOException {
        assertEquals("\"a,b\"", CsvSnapshotCodec.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvSnapshotCodec.escape("say \"hi\""));
        assertEquals(List.of("a,b", "c", ""), CsvSnapshotCodec.parseLine("\"a,b\",c,", 1));
    }
}
