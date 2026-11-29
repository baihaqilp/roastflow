package com.flx.porto.roastflow.codeformat.model;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodePatternTest {

    private static final LocalDate DATE = LocalDate.of(2026, 3, 7);

    @Test
    void shouldRenderEveryDateTokenAndPadTheSequence() {

        CodePattern pattern = CodePattern.parse("CH-{YYYY}{YY}{MM}{DD}-{SEQ:4}", CodeType.CHERRY_LOT);

        assertThat(pattern.render(DATE, 7, Map.of())).isEqualTo("CH-20262603" + "07-0007");
    }

    @Test
    void shouldTreatTheWidthAsAMinimumSoLargeNumbersStillFit() {

        CodePattern pattern = CodePattern.parse("{PARENT}-G{SEQ:1}", CodeType.SORTED_GOOD);

        assertThat(pattern.render(DATE, 10, Map.of("PARENT", "GB-2026-0001"))).isEqualTo("GB-2026-0001-G10");
        assertThat(CodePattern.parse("RB{YY}{SEQ}", CodeType.ROASTING_BATCH).render(DATE, 3, Map.of())).isEqualTo("RB263");
    }

    @Test
    void shouldFillTheMethodForProcessingAndGreenBeanCodes() {

        CodePattern pattern = CodePattern.parse("{METHOD}/{YYYY}/{SEQ:3}", CodeType.PROCESSING_BATCH);

        assertThat(pattern.render(DATE, 12, Map.of("METHOD", "WAS"))).isEqualTo("WAS/2026/012");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "CHERRY_LOT       | CH-{YYYY}                 | {SEQ} exactly once",
            "CHERRY_LOT       | CH-{YYYY}-{SEQ}-{SEQ}     | {SEQ} exactly once",
            "CHERRY_LOT       | CH-{SEQ:4}                | {YYYY} or {YY}",
            "SORTED_DEFECT    | {YYYY}-D{SEQ}             | {PARENT}",
            "CHERRY_LOT       | CH-{YYYY}-{METHOD}-{SEQ}  | Unknown token {METHOD}",
            "ROASTING_BATCH   | RB-{YYYY}-{PARENT}-{SEQ}  | Unknown token {PARENT}",
            "CHERRY_LOT       | CH-{yyyy}-{SEQ}           | may only contain",
            "CHERRY_LOT       | CH {YYYY}-{SEQ}           | may only contain",
            "CHERRY_LOT       | CH-{YYYY:2}-{SEQ}         | Only {SEQ} takes a width",
            "CHERRY_LOT       | CH-{YYYY}-{SEQ:7}         | between 1 and 6",
            "CHERRY_LOT       | CH-{YYYY}-{SEQ:0}         | between 1 and 6",
    })
    void shouldRejectFormatsThatCouldClashOrAreMalformed(CodeType type, String pattern, String message) {

        assertThatThrownBy(() -> CodePattern.parse(pattern, type))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining(message);
    }

    @Test
    void shouldRejectAnEmptyOrOverlongFormat() {

        assertThatThrownBy(() -> CodePattern.parse(" ", CodeType.CHERRY_LOT)).hasMessage("Code format is required");
        assertThatThrownBy(() -> CodePattern.parse("A".repeat(95) + "{YYYY}{SEQ}", CodeType.CHERRY_LOT))
                .hasMessageContaining("100 characters");
    }

    @Test
    void shouldRefuseACodeLongerThanTheColumn() {

        CodePattern pattern = CodePattern.parse("A".repeat(45) + "-{YYYY}{SEQ}", CodeType.CHERRY_LOT);

        assertThatThrownBy(() -> pattern.render(DATE, 1, Map.of()))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("exceeds 50 characters");
    }
}
