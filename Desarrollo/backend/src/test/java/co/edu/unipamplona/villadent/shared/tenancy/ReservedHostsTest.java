package co.edu.unipamplona.villadent.shared.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CP-RF14-19: the reserved-host list keeps a default and normalizes like the old parsers. */
class ReservedHostsTest {

    @Test
    @DisplayName("CP-RF14-19: blank or unset keeps the system default")
    void blankOrUnsetKeepsDefault() {
        List<String> expected = List.of(ReservedHosts.SYSTEM_DEFAULT);

        assertThat(ReservedHosts.resolve(null)).isEqualTo(expected);
        assertThat(ReservedHosts.resolve("")).isEqualTo(expected);
        assertThat(ReservedHosts.resolve("   ")).isEqualTo(expected);
        assertThat(ReservedHosts.resolve(" , ,")).isEqualTo(expected);
    }

    @Test
    @DisplayName("CP-RF14-19: normalization trims, lowercases, strips the port and drops empties")
    void normalizesLikeTheRemovedParsers() {
        assertThat(ReservedHosts.parse(" A.Test:8443 ,,B.test , :99 "))
                .isEqualTo(List.of("a.test", "b.test"));
        assertThat(ReservedHosts.parse("X.test:8443 ,y.test"))
                .isEqualTo(List.of("x.test", "y.test"));
        assertThat(ReservedHosts.parse(null)).isEmpty();
    }

    @Test
    @DisplayName("CP-RF14-19: an explicit list replaces the default")
    void explicitListReplacesTheDefault() {
        assertThat(ReservedHosts.resolve("solo.example.test"))
                .isEqualTo(List.of("solo.example.test"))
                .doesNotContain(ReservedHosts.SYSTEM_DEFAULT);
    }
}
