package pt.cvscout.vaga;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/vagas")
public class VagaController {

    private final VagaService service;

    public VagaController(VagaService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VagaDtos.VagaResposta criar(@Valid @RequestBody VagaDtos.VagaPedido pedido) {
        return service.criar(pedido);
    }

    @GetMapping
    public List<VagaDtos.VagaResposta> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public VagaDtos.VagaResposta obter(@PathVariable UUID id) {
        return service.obter(id);
    }

    @PutMapping("/{id}")
    public VagaDtos.VagaResposta atualizar(@PathVariable UUID id, @Valid @RequestBody VagaDtos.VagaPedido pedido) {
        return service.atualizar(id, pedido);
    }

    @PostMapping("/{id}/fechar")
    public VagaDtos.VagaResposta fechar(@PathVariable UUID id) {
        return service.fechar(id);
    }
}
