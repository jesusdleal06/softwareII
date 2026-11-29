package co.edu.unipamplona.villadent.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * The CORS origins the security filter chain answers with. In local development each
 * clinic is served from {@code {slug}.localhost} over plain http, so a same-origin
 * POST from the panel or the public site carries that origin; production keeps https
 * only.
 */
class SecurityConfigCorsOriginsTest {

    @SuppressWarnings("unchecked")
    private static CorsConfiguration configuration(String platformDomain) {
        ObjectProvider<ClinicRepository> clinics = mock(ObjectProvider.class);
        CorsConfigurationSource source = new SecurityConfig().corsConfigurationSource(platformDomain, clinics);
        return source.getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/api/v1/auth/login"));
    }

    @Test
    @DisplayName("CP-RF14-14: a clinic host over http is allowed when the platform domain is localhost")
    void clinicHostsAreAllowedOnALoopbackPlatformDomain() {
        CorsConfiguration configuration = configuration("localhost");

        assertThat(configuration.checkOrigin("http://villadent.localhost:4291"))
                .isEqualTo("http://villadent.localhost:4291");
        assertThat(configuration.checkOrigin("http://demo.localhost:4291"))
                .isEqualTo("http://demo.localhost:4291");
        assertThat(configuration.checkOrigin("http://admin.localhost:4200"))
                .isEqualTo("http://admin.localhost:4200");
    }

    @Test
    @DisplayName("127.0.0.1 as the platform domain is a loopback development domain too")
    void loopbackIpPlatformDomainAllowsClinicHosts() {
        CorsConfiguration configuration = configuration("127.0.0.1");

        assertThat(configuration.checkOrigin("http://villadent.localhost:4291"))
                .isEqualTo("http://villadent.localhost:4291");
    }

    @Test
    @DisplayName("A production platform domain still rejects a plain-http origin")
    void productionDomainRejectsPlainHttp() {
        CorsConfiguration configuration = configuration("agendapro.co");

        assertThat(configuration.checkOrigin("http://villadent.agendapro.co:4291")).isNull();
        assertThat(configuration.checkOrigin("http://villadent.agendapro.co")).isNull();
        assertThat(configuration.checkOrigin("http://villadent.localhost:4291")).isNull();
        assertThat(configuration.checkOrigin("https://agendapro.co")).isEqualTo("https://agendapro.co");
        assertThat(configuration.checkOrigin("https://villadent.agendapro.co"))
                .isEqualTo("https://villadent.agendapro.co");
    }

    @Test
    @DisplayName("The local origins that already worked are preserved, and no origin is open")
    void existingDevelopmentOriginsArePreserved() {
        CorsConfiguration configuration = configuration("agendapro.co");

        assertThat(configuration.checkOrigin("http://localhost:4200")).isEqualTo("http://localhost:4200");
        assertThat(configuration.checkOrigin("http://127.0.0.1:4200")).isEqualTo("http://127.0.0.1:4200");
        assertThat(configuration.checkOrigin("*")).isNull();
        assertThat(configuration.checkOrigin("https://evil.example.com")).isNull();
    }
}
