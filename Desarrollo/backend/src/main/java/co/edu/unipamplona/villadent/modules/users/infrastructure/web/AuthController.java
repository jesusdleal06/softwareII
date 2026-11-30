package co.edu.unipamplona.villadent.modules.users.infrastructure.web;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.LoginUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.LoginUseCase.LoginCommand;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.VerifyEmailUseCase;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final LoginUseCase loginUseCase;
    private final VerifyEmailUseCase verifyEmailUseCase;
    private final UserWebMapper mapper;

    public AuthController(
            LoginUseCase loginUseCase, VerifyEmailUseCase verifyEmailUseCase, UserWebMapper mapper) {
        this.loginUseCase = loginUseCase;
        this.verifyEmailUseCase = verifyEmailUseCase;
        this.mapper = mapper;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        LoginCommand command = mapper.toCommand(request);
        LoginCommand scoped = new LoginCommand(
                command.email(),
                command.password(),
                TenantContext.currentClinicId().orElse(null),
                TenantContext.loginFallbackClinicId().orElse(null));
        return mapper.toLoginResponse(loginUseCase.login(scoped));
    }

    /**
     * Public: the confirmation link of a new account arrives by mail, so the person that
     * opens it has no session yet. The token is the only credential of this call.
     */
    @PostMapping("/verify-email")
    public VerifyEmailResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return mapper.toVerifyEmailResponse(verifyEmailUseCase.verify(request.token()));
    }
}
