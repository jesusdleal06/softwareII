package co.edu.unipamplona.villadent.shared.whatsapp;

import org.springframework.web.client.RestClientResponseException;

/**
 * Recognises the Meta Graph authentication error that means the stored token is
 * no longer valid: an {@code OAuthException} with error code {@code 190}.
 */
public final class MetaAuthenticationErrors {

    private static final int EXPIRED_ACCESS_TOKEN = 190;

    private MetaAuthenticationErrors() {
    }

    public static boolean isAuthenticationError(RestClientResponseException failure) {
        String body = failure.getResponseBodyAsString();
        return body != null
                && body.contains("\"code\":" + EXPIRED_ACCESS_TOKEN)
                && body.contains("OAuthException");
    }
}
