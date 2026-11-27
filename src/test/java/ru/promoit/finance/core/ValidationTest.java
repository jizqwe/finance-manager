package ru.promoit.finance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.promoit.finance.core.exception.ValidationException;

class ValidationTest {

    @Test
    void parsesAmountsWithDotOrComma() {
        assertEquals(new BigDecimal("1500.00"), Validation.parseAmount("1500"));
        assertEquals(new BigDecimal("99.90"), Validation.parseAmount("99,9"));
        assertEquals(new BigDecimal("0.01"), Validation.parseAmount(" 0.01 "));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "-5", "0", "1.234", "1e3x", "10000000000000", " "})
    void rejectsInvalidAmounts(String raw) {
        assertThrows(ValidationException.class, () -> Validation.parseAmount(raw));
    }

    @Test
    void allowsZeroBudget() {
        assertEquals(new BigDecimal("0.00"), Validation.parseBudget("0"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "a,b", "Еда\"", "1234567890123456789012345678901234567890X"})
    void rejectsInvalidCategories(String raw) {
        assertThrows(ValidationException.class, () -> Validation.category(raw));
    }

    @Test
    void normalizesCategoryWhitespace() {
        assertEquals("Коммунальные услуги", Validation.category("  Коммунальные   услуги "));
    }

    @Test
    void validatesLoginAndPassword() {
        assertEquals("anna_k", Validation.login("Anna_K"));
        assertThrows(ValidationException.class, () -> Validation.login("ан"));
        assertThrows(ValidationException.class, () -> Validation.login("a b c"));
        assertThrows(ValidationException.class, () -> Validation.password("123"));
        assertThrows(ValidationException.class, () -> Validation.password("with space"));
    }

    @Test
    void parsesDates() {
        assertEquals(LocalDate.of(2026, 1, 31), Validation.date("2026-01-31"));
        assertThrows(ValidationException.class, () -> Validation.date("31.01.2026"));
    }
}
