package pt.cvscout.empresa;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.cvscout.auth.TenantContext;

/** Definições da empresa. Alterar a retenção não muda os prazos de candidatos já existentes. */
@RestController
@RequestMapping("/api/empresa")
public class EmpresaController {

    public record Definicoes(String nome, String slug, int retencaoMeses) {
    }

    public record DefinicoesPedido(@NotBlank @Size(max = 200) String nome,
                                   @NotNull @Min(1) @Max(36) Integer retencaoMeses) {
    }

    private final EmpresaRepository empresas;

    public EmpresaController(EmpresaRepository empresas) {
        this.empresas = empresas;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Definicoes obter() {
        return definicoes(atual());
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Definicoes atualizar(@Valid @RequestBody DefinicoesPedido pedido) {
        Empresa e = atual();
        e.setNome(pedido.nome().strip());
        e.setRetencaoMeses(pedido.retencaoMeses());
        return definicoes(e);
    }

    private Empresa atual() {
        return empresas.findById(TenantContext.empresaId()).orElseThrow();
    }

    private static Definicoes definicoes(Empresa e) {
        return new Definicoes(e.getNome(), e.getSlug(), e.getRetencaoMeses());
    }
}
