package co.edu.unipamplona.villadent.shared.email;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Downloads a logo from an allowed host to carry it inside the message. It only reads
 * raster images the mail clients all paint (PNG, JPEG, WebP), caps the size, follows no
 * redirect —a redirect would escape the allowed host— and gives up quickly: the send of
 * a mail must never wait on a slow site, and a logo is never worth a failed delivery.
 */
public class HttpEmailLogoLoader implements EmailLogoLoader {

    private static final Logger LOG = LoggerFactory.getLogger(HttpEmailLogoLoader.class);

    /** A logo is a header ornament; anything larger is not a logo. */
    static final int MAX_BYTES = 512 * 1024;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(3);

    private final HttpClient client;

    public HttpEmailLogoLoader() {
        this.client = HttpClient.newBuilder()
                // HTTP/1.1 on purpose: the mail only needs the bytes, and a server that
                // ignores the HTTP/2 upgrade (the Angular dev server among them) leaves the
                // request hanging until the timeout, which takes the logo away silently.
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public Optional<InlineImage> load(String url, Set<String> allowedHosts) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
        if (!allowed(uri, allowedHosts)) {
            return Optional.empty();
        }
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        try {
            HttpResponse<InputStream> response =
                    client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                return read(response, body);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (IOException | RuntimeException exception) {
            LOG.debug("The logo {} could not be read: {}", url, exception.toString());
            return Optional.empty();
        }
    }

    private static boolean allowed(URI uri, Set<String> allowedHosts) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        return ("https".equals(scheme) || "http".equals(scheme))
                && !host.isEmpty()
                && allowedHosts.contains(host);
    }

    private static Optional<InlineImage> read(HttpResponse<InputStream> response, InputStream body)
            throws IOException {
        if (response.statusCode() != 200) {
            return Optional.empty();
        }
        String type = response.headers()
                .firstValue("Content-Type")
                .orElse("")
                .split(";")[0]
                .trim()
                .toLowerCase(Locale.ROOT);
        String extension = switch (type) {
            case "image/png" -> "png";
            case "image/jpeg", "image/jpg" -> "jpg";
            case "image/webp" -> "webp";
            default -> null;
        };
        if (extension == null) {
            return Optional.empty();
        }
        byte[] bytes = body.readNBytes(MAX_BYTES + 1);
        if (bytes.length == 0 || bytes.length > MAX_BYTES) {
            return Optional.empty();
        }
        return Optional.of(new InlineImage(
                EmailBrand.LOGO_CONTENT_ID, "logo." + extension, type, bytes));
    }
}
