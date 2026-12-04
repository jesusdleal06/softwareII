package co.edu.unipamplona.villadent.shared.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The logo is downloaded at send time, so the loader must never wait long, never leave the
 * allowed hosts and never carry anything that is not a raster image a client paints.
 */
class HttpEmailLogoLoaderTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2, 3};

    private HttpServer server;
    private URI base;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/logo.png", exchange -> respond(exchange, 200, "image/png", PNG));
        server.createContext("/page", exchange -> respond(exchange, 200, "text/html", PNG));
        server.createContext("/missing", exchange -> respond(exchange, 404, "image/png", PNG));
        server.createContext("/huge.png", exchange -> respond(
                exchange, 200, "image/png", new byte[HttpEmailLogoLoader.MAX_BYTES + 1]));
        server.start();
        base = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static void respond(
            HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", type);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static Set<String> allowed() {
        return Set.of("127.0.0.1", "res.cloudinary.com");
    }

    @Test
    @DisplayName("The logo of an allowed host travels inline with the content id of the header")
    void readsTheLogo() {
        Optional<InlineImage> image =
                new HttpEmailLogoLoader().load(base + "/logo.png", allowed());

        assertThat(image).isPresent();
        assertThat(image.get().contentId()).isEqualTo(EmailBrand.LOGO_CONTENT_ID);
        assertThat(image.get().fileName()).isEqualTo("logo.png");
        assertThat(image.get().mimeType()).isEqualTo("image/png");
        assertThat(image.get().content()).isEqualTo(PNG);
    }

    @Test
    @DisplayName("A host outside the allowlist is never read")
    void refusesAnUnknownHost() {
        assertThat(new HttpEmailLogoLoader()
                        .load("https://example.test/logo.png", allowed()))
                .isEmpty();
    }

    @Test
    @DisplayName("Only raster images travel: an HTML answer is not a logo")
    void refusesWhatItCannotPaint() {
        assertThat(new HttpEmailLogoLoader().load(base + "/page", allowed())).isEmpty();
    }

    @Test
    @DisplayName("An answer that is not 200 leaves the mail without a logo")
    void refusesAFailedAnswer() {
        assertThat(new HttpEmailLogoLoader().load(base + "/missing", allowed())).isEmpty();
    }

    @Test
    @DisplayName("A file over the cap is refused, so a site cannot grow the mail")
    void refusesAnOversizedFile() {
        assertThat(new HttpEmailLogoLoader().load(base + "/huge.png", allowed())).isEmpty();
    }

    @Test
    @DisplayName("Only an http(s) address is read")
    void refusesAnotherScheme() {
        assertThat(new HttpEmailLogoLoader()
                        .load("file:///etc/passwd", Set.of("127.0.0.1")))
                .isEmpty();
    }

    @Test
    @DisplayName("A malformed address is silence, not an exception")
    void refusesGarbage() {
        assertThat(new HttpEmailLogoLoader().load("not a url", allowed())).isEmpty();
    }
}
