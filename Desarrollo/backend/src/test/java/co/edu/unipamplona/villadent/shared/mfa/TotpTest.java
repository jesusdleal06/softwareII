package co.edu.unipamplona.villadent.shared.mfa;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.OptionalLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The algorithm of the second factor against the reference vectors of RFC 4226
 * (appendix D) and RFC 6238 (appendix B). Both use the same ASCII secret
 * {@code 12345678901234567890}; the RFC 6238 vectors are given in 8 digits so the
 * dynamic truncation is checked on a wider value than the 6 the API asks for.
 */
class TotpTest {

    private static final byte[] RFC_SECRET = "12345678901234567890".getBytes(US_ASCII);

    private static final String[] RFC_4226_CODES = {
        "755224", "287082", "359152", "969429", "338314",
        "254676", "287922", "162583", "399871", "520489"
    };

    private static final long[] RFC_6238_TIMES = {
        59L, 1_111_111_109L, 1_111_111_111L, 1_234_567_890L, 2_000_000_000L, 20_000_000_000L
    };

    private static final String[] RFC_6238_CODES = {
        "94287082", "07081804", "14050471", "89005924", "69279037", "65353130"
    };

    @Test
    @DisplayName("RFC 4226 appendix D: the ten reference codes of counters 0 to 9")
    void hotpReferenceVectors() {
        for (int counter = 0; counter < RFC_4226_CODES.length; counter++) {
            assertThat(Totp.codeAt(RFC_SECRET, counter, 6))
                    .as("counter %d", counter)
                    .isEqualTo(RFC_4226_CODES[counter]);
        }
    }

    @Test
    @DisplayName("RFC 6238 appendix B: the SHA-1 vectors at their reference timestamps")
    void totpReferenceVectors() {
        for (int index = 0; index < RFC_6238_TIMES.length; index++) {
            long step = Totp.stepAt(Instant.ofEpochSecond(RFC_6238_TIMES[index]), 30);
            assertThat(Totp.codeAt(RFC_SECRET, step, 8))
                    .as("T=%d", RFC_6238_TIMES[index])
                    .isEqualTo(RFC_6238_CODES[index]);
        }
    }

    @Test
    @DisplayName("A code of six digits is zero padded, not shortened")
    void codesKeepSixDigits() {
        assertThat(Totp.codeAt(RFC_SECRET, 1_000L, 6)).hasSize(6);
        assertThat(Totp.codeAt(RFC_SECRET, 1_000L, 6)).matches("\\d{6}");
    }

    @Test
    @DisplayName("La ventana acepta el paso actual y solo un paso a cada lado")
    void windowAcceptsOnlyOneStepEitherSide() {
        Instant now = Instant.ofEpochSecond(1_700_000_000L);
        long step = Totp.stepAt(now, 30);

        assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, step, 6), now, 30, 1))
                .as("the current step")
                .hasValue(step);
        assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, step - 1, 6), now, 30, 1))
                .as("one step behind, for a phone that runs slow")
                .hasValue(step - 1);
        assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, step + 1, 6), now, 30, 1))
                .as("one step ahead, for a phone that runs fast")
                .hasValue(step + 1);
        assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, step - 2, 6), now, 30, 1))
                .as("two steps behind is outside the window")
                .isEmpty();
        assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, step + 2, 6), now, 30, 1))
                .as("two steps ahead is outside the window")
                .isEmpty();
    }

    @Test
    @DisplayName("Un código de un paso ya usado se rechaza aunque siga en la ventana")
    void aUsedStepIsRejected() {
        Instant now = Instant.ofEpochSecond(1_700_000_000L);
        long step = Totp.stepAt(now, 30);
        String code = Totp.codeAt(RFC_SECRET, step, 6);

        assertThat(Totp.match(RFC_SECRET, code, now, 30, 1, step - 1))
                .as("nothing has been used yet")
                .hasValue(step);
        assertThat(Totp.match(RFC_SECRET, code, now, 30, 1, step))
                .as("the same step cannot be accepted twice")
                .isEmpty();
        assertThat(Totp.match(RFC_SECRET, code, now, 30, 1, step + 1))
                .as("a code of an older step is not accepted after a newer one")
                .isEmpty();
    }

    @Test
    @DisplayName("Un código mal formado no se acepta y no revienta la petición")
    void malformedCodesAreRejected() {
        Instant now = Instant.ofEpochSecond(1_700_000_000L);

        assertThat(Totp.match(RFC_SECRET, "12345", now, 30, 1)).isEmpty();
        assertThat(Totp.match(RFC_SECRET, "1234567", now, 30, 1)).isEmpty();
        assertThat(Totp.match(RFC_SECRET, "12345a", now, 30, 1)).isEmpty();
        assertThat(Totp.match(RFC_SECRET, "      ", now, 30, 1)).isEmpty();
        assertThat(Totp.match(RFC_SECRET, null, now, 30, 1)).isEmpty();
        assertThat(Totp.match(RFC_SECRET, " 123456 ", now, 30, 1))
                .as("the spaces around the code are trimmed")
                .isEqualTo(Totp.match(RFC_SECRET, "123456", now, 30, 1));
    }

    @Test
    @DisplayName("Un secreto nuevo son 160 bits aleatorios en base32, y dos secretos nunca coinciden")
    void newSecretsAreRandomBase32() {
        String first = Totp.newSecret();
        String second = Totp.newSecret();

        assertThat(first).isNotEqualTo(second);
        assertThat(Base32.decode(first)).hasSize(Totp.SECRET_BYTES);
        assertThat(Base32.decode(second)).hasSize(Totp.SECRET_BYTES);
        assertThat(Base32.encode(Base32.decode(first))).isEqualTo(first);
    }

    @Test
    @DisplayName("Base32 va y vuelve, y coincide con el vector de RFC 4648 del secreto de referencia")
    void base32RoundTrip() {
        assertThat(Base32.encode(RFC_SECRET)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(Base32.decode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")).isEqualTo(RFC_SECRET);

        byte[] bytes = new byte[0];
        assertThat(Base32.decode(Base32.encode(bytes))).isEmpty();

        byte[] everyByte = new byte[256];
        for (int index = 0; index < everyByte.length; index++) {
            everyByte[index] = (byte) index;
        }
        assertThat(Base32.decode(Base32.encode(everyByte))).isEqualTo(everyByte);
    }

    @Test
    @DisplayName("Base32 acepta minúsculas y espacios del secreto escrito a mano y rechaza lo demás")
    void base32IsForgivingWithHandWrittenSecrets() {
        assertThat(Base32.decode("gezd gnbv gy3t qojq gezd gnbv gy3t qojq")).isEqualTo(RFC_SECRET);
        assertThatThrownBy(() -> Base32.decode("GEZD1NBV"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base32.decode(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Un paso negativo no existe y el instante se redondea hacia abajo")
    void stepsAreWholeAndFloorRounded() {
        assertThat(Totp.stepAt(Instant.ofEpochSecond(0L), 30)).isZero();
        assertThat(Totp.stepAt(Instant.ofEpochSecond(29L), 30)).isZero();
        assertThat(Totp.stepAt(Instant.ofEpochSecond(30L), 30)).isEqualTo(1L);

        OptionalLong beforeEpoch = Totp.match(RFC_SECRET, "000000", Instant.ofEpochSecond(0L), 30, 2);
        assertThat(beforeEpoch).isEmpty();
    }
}
