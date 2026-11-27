package ru.promoit.finance.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.promoit.finance.core.exception.ValidationException;

class CommandLineTest {

    @Test
    void parsesQuotedArgumentsAndOptions() {
        CommandLine cmd = CommandLine.parse("Expense 3000 \"Коммунальные услуги\" за май --file \"my report.txt\"");
        assertEquals("expense", cmd.command());
        assertEquals(List.of("3000", "Коммунальные услуги", "за", "май"), cmd.positional());
        assertEquals("за май", cmd.rest(2));
        assertEquals("my report.txt", cmd.option("file").orElseThrow());
    }

    @Test
    void ignoresByteOrderMarkAndExtraSpaces() {
        assertEquals(List.of("register", "anna", "secret1"), CommandLine.tokenize("﻿register   anna\tsecret1 "));
        assertTrue(CommandLine.tokenize("   ").isEmpty());
        assertEquals(List.of(""), CommandLine.tokenize("\"\""));
    }

    @Test
    void reportsUsageErrors() {
        assertThrows(ValidationException.class, () -> CommandLine.parse("expense 10 \"Еда"));
        assertThrows(ValidationException.class, () -> CommandLine.parse("summary --file"));
        CommandLine cmd = CommandLine.parse("stats --verbose yes");
        assertThrows(ValidationException.class, () -> cmd.requireOptions(Set.of("file")));
        assertThrows(ValidationException.class, () -> cmd.arg(0, "stats"));
        assertThrows(ValidationException.class, () -> CommandLine.parse("budgets a b").requireMaxArgs(0, "budgets"));
    }

    @Test
    void rendersAlignedTable() {
        String table = new TextTable("Категория", "Сумма").alignRight(1)
                .row("Еда", "800.00")
                .row("Коммунальные услуги", "3,000.00")
                .render("");
        String[] lines = table.split(System.lineSeparator());
        assertEquals(4, lines.length);
        assertEquals(lines[2].length(), lines[3].length());
        assertTrue(lines[2].endsWith("  800.00"));
    }
}
