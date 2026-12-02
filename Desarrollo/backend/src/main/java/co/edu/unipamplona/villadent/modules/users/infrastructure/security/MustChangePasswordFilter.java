package co.edu.unipamplona.villadent.modules.users.infrastructure.security;

import co.edu.unipamplona.villadent.modules.users.domain.model.User;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Server-side enforcement of the temporary password: while an account carries the flag,
 * every authenticated call except {@code PUT /api/v1/auth/password} answers 403 with the
 * message that asks to change it. The flag is read from the account on every request, so
 * the change takes effect immediately on the session that performed it — a JWT claim
 * would keep the old state until the token expired.
 */
public class MustChangePasswordFilter extends OncePerRequestFilter {

    public static final String CODE = "PASSWORD_CHANGE_REQUIRED";
    public static final String MESSAGE = "Debes cambiar tu contraseña temporal.";

    private static final String CHANGE_PASSWORD_PATH = "/api/v1/auth/password";

    private final UserRepository users;
    private final ObjectMapper objectMapper;

    public MustChangePasswordFilter(UserRepository users, ObjectMapper objectMapper) {
        this.users = users;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (isAllowed(request) || !isFlaggedStaff()) {
            chain.doFilter(request, response);
            return;
        }
        writeChangeRequired(response);
    }

    private boolean isAllowed(HttpServletRequest request) {
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || ("PUT".equalsIgnoreCase(request.getMethod())
                    && CHANGE_PASSWORD_PATH.equals(request.getRequestURI()));
    }

    private boolean isFlaggedStaff() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            return false;
        }
        Object userId = token.getToken().getClaim("userId");
        if (!(userId instanceof Number number)) {
            return false;
        }
        return users.findById(number.longValue())
                .map(User::mustChangePassword)
                .orElse(false);
    }

    private void writeChangeRequired(HttpServletResponse response) throws IOException {
        ProblemDetail problemDetail =
                ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, MESSAGE);
        problemDetail.setTitle(CODE);
        problemDetail.setProperty("code", CODE);
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(problemDetail));
    }
}
