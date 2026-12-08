package pt.cvscout.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegistoPedido(
            @NotBlank @Size(max = 200) String nomeEmpresa,
            @NotBlank @Size(max = 200) String nome,
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 8, max = 100) String password) {
    }

    public record LoginPedido(@NotBlank String email, @NotBlank String password) {
    }

    public record TokenResposta(String token) {
    }

    public record NovoUtilizadorPedido(
            @NotBlank @Size(max = 200) String nome,
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotNull Papel papel) {
    }

    public record IdResposta(UUID id) {
    }
}
