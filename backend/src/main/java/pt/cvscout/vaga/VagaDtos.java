package pt.cvscout.vaga;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class VagaDtos {

    private VagaDtos() {
    }

    public record VagaPedido(
            @NotBlank @Size(max = 200) String titulo,
            @Size(max = 10_000) String descricao,
            @NotNull @Size(max = 50) List<@Valid RequisitoPedido> requisitos) {
    }

    public record RequisitoPedido(
            @NotBlank @Size(max = 200) String texto,
            @NotNull TipoRequisito tipo,
            @Min(1) @Max(5) Integer peso) {

        int pesoOuOmissao() {
            return peso == null ? 1 : peso;
        }
    }

    public record RequisitoResposta(UUID id, String texto, TipoRequisito tipo, int peso) {
        static RequisitoResposta de(Requisito r) {
            return new RequisitoResposta(r.getId(), r.getTexto(), r.getTipo(), r.getPeso());
        }
    }

    public record VagaResposta(UUID id, String titulo, String descricao, EstadoVaga estado, String linkPublico,
                               Instant criadaEm, List<RequisitoResposta> requisitos) {
    }
}
