package pt.cvscout.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/api/auth/registo")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.TokenResposta registar(@Valid @RequestBody AuthDtos.RegistoPedido pedido) {
        return new AuthDtos.TokenResposta(authService.registar(pedido));
    }

    @PostMapping("/api/auth/login")
    public AuthDtos.TokenResposta login(@Valid @RequestBody AuthDtos.LoginPedido pedido) {
        return new AuthDtos.TokenResposta(authService.login(pedido));
    }

    @PostMapping("/api/utilizadores")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.IdResposta criarUtilizador(@Valid @RequestBody AuthDtos.NovoUtilizadorPedido pedido) {
        return new AuthDtos.IdResposta(authService.criarUtilizador(TenantContext.empresaId(), pedido));
    }
}
