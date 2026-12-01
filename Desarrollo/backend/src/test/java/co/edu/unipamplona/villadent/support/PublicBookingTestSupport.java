package co.edu.unipamplona.villadent.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Drives the public phone verification flow like the real patient: start a verification, send the
 * code from WhatsApp (a signed webhook POST) and exchange the verified phone for a booking token.
 */
public final class PublicBookingTestSupport {

    public static final String APP_SECRET = "test-app-secret";
    public static final String VERIFY_TOKEN = "test-verify-token";
    public static final String BUSINESS_NUMBER = "573160992256";
    public static final String PHONE_NUMBER_ID = "demo-phone-number-id";

    private static final String CODE_REQUESTS = "/api/v1/public/phone-verifications";
    private static final String WEBHOOK = "/api/v1/public/whatsapp/webhook";

    private PublicBookingTestSupport() {
    }

    public record Started(String verificationId, String code) {
    }

    public static Started start(MockMvc mockMvc, String phone) throws Exception {
        MvcResult result = mockMvc.perform(post(CODE_REQUESTS)
                        .with(request -> {
                            request.setRemoteAddr(randomIp());
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"%s\"}".formatted(phone)))
                .andExpect(status().isCreated())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        return new Started(
                JsonPath.read(body, "$.verificationId"),
                JsonPath.read(body, "$.code"));
    }

    public static String obtainToken(MockMvc mockMvc, String phone) throws Exception {
        Started started = start(mockMvc, phone);
        sendMessage(mockMvc, "57" + phone,
                "Mi código de verificación Villadent es " + started.code());
        MvcResult result = mockMvc.perform(post(CODE_REQUESTS + "/{verificationId}/token",
                        started.verificationId()))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.verificationToken");
    }

    public static void sendMessage(MockMvc mockMvc, String from, String text) throws Exception {
        sendMessage(mockMvc, from, text, PHONE_NUMBER_ID);
    }

    public static void sendMessage(MockMvc mockMvc, String from, String text, String phoneNumberId)
            throws Exception {
        byte[] body = payload(from, text, phoneNumberId).getBytes(StandardCharsets.UTF_8);
        mockMvc.perform(post(WEBHOOK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", signature(body))
                        .content(body))
                .andExpect(status().isOk());
    }

    public static String payload(String from, String text) {
        return payload(from, text, PHONE_NUMBER_ID);
    }

    public static String payload(String from, String text, String phoneNumberId) {
        String escaped = text.replace("\\", "\\\\").replace("\"", "\\\"");
        return """
                {"object":"whatsapp_business_account","entry":[{"id":"1","changes":[{"field":"messages","value":{"messaging_product":"whatsapp","metadata":{"display_phone_number":"%s","phone_number_id":"%s"},"messages":[{"from":"%s","id":"wamid.1","timestamp":"1","type":"text","text":{"body":"%s"}}]}}]}]}
                """.formatted(BUSINESS_NUMBER, phoneNumberId, from, escaped);
    }

    public static String signature(byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(APP_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not sign the test webhook.", exception);
        }
    }

    /**
     * Random remote address: the per-IP limit counts stored rows, so tests must not share one address.
     */
    public static String randomIp() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(
                random.nextInt(256), random.nextInt(256), random.nextInt(1, 255));
    }
}
