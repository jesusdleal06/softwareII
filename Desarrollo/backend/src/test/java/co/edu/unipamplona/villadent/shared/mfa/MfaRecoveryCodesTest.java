package co.edu.unipamplona.villadent.shared.mfa;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Recovery codes: ten of them, unique, human readable and never stored in clear
 * text. Two ways of writing the same code must hash to the same value, because the
 * staff retypes them from a printed sheet.
 */
class MfaRecoveryCodesTest {

    @Test
    @DisplayName("Cada configuración entrega diez códigos distintos y legibles")
    void handsOutTenDistinctCodes() {
        List<String> codes = RecoveryCodes.newCodes();

        assertThat(codes).hasSize(RecoveryCodes.COUNT);
        assertThat(Set.copyOf(codes)).as("no code is repeated").hasSize(RecoveryCodes.COUNT);
        assertThat(codes).allSatisfy(code -> assertThat(RecoveryCodes.normalize(code)).hasSize(8));
    }

    @Test
    @DisplayName("Dos configuraciones no comparten ningún código")
    void twoEnrollmentsNeverShareACode() {
        Set<String> first = Set.copyOf(RecoveryCodes.newCodes());
        Set<String> second = Set.copyOf(RecoveryCodes.newCodes());

        assertThat(first).doesNotContainAnyElementsOf(second);
    }

    @Test
    @DisplayName("El código se normaliza: mayúsculas y sin separadores")
    void normalizationAcceptsWhatPeopleType() {
        assertThat(RecoveryCodes.normalize("abcd-efgh")).isEqualTo("ABCDEFGH");
        assertThat(RecoveryCodes.normalize(" abcd efgh ")).isEqualTo("ABCDEFGH");
        assertThat(RecoveryCodes.normalize("ABCD_EFGH")).isEqualTo("ABCDEFGH");
        assertThat(RecoveryCodes.normalize(null)).isEmpty();
    }

    @Test
    @DisplayName("El hash es SHA-256 en hexadecimal del código normalizado y no revela el código")
    void hashIsSha256OfTheNormalizedCode() {
        String hash = RecoveryCodes.hash("abcd-efgh");

        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(RecoveryCodes.hash("ABCDEFGH")).isEqualTo(hash);
        assertThat(RecoveryCodes.hash("abcd efgh")).isEqualTo(hash);
        assertThat(hash).doesNotContain("ABCD");
        assertThat(RecoveryCodes.hash("ABCDEFGI")).isNotEqualTo(hash);
    }
}
