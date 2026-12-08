package pt.cvscout.vaga;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.cvscout.auth.TenantContext;
import pt.cvscout.comum.NaoEncontradoException;

import java.util.List;
import java.util.UUID;

@Service
public class VagaService {

    private final VagaRepository vagas;
    private final String frontendUrl;

    public VagaService(VagaRepository vagas, @Value("${cvscout.frontend-url}") String frontendUrl) {
        this.vagas = vagas;
        this.frontendUrl = frontendUrl;
    }

    /** Vaga da empresa do utilizador atual; 404 se não existir ou for de outra empresa. */
    @Transactional(readOnly = true)
    public Vaga obterDaEmpresa(UUID vagaId) {
        return vagas.findByIdAndEmpresaId(vagaId, TenantContext.empresaId())
                .orElseThrow(() -> new NaoEncontradoException("vaga_nao_encontrada"));
    }

    @Transactional
    public VagaDtos.VagaResposta criar(VagaDtos.VagaPedido pedido) {
        Vaga vaga = new Vaga(TenantContext.empresaId(), pedido.titulo(), pedido.descricao());
        vaga.substituirRequisitos(paraNovos(pedido.requisitos()));
        return resposta(vagas.save(vaga));
    }

    @Transactional(readOnly = true)
    public List<VagaDtos.VagaResposta> listar() {
        return vagas.findByEmpresaIdOrderByCriadaEmDesc(TenantContext.empresaId()).stream()
                .map(this::resposta).toList();
    }

    @Transactional(readOnly = true)
    public VagaDtos.VagaResposta obter(UUID id) {
        return resposta(obterDaEmpresa(id));
    }

    @Transactional
    public VagaDtos.VagaResposta atualizar(UUID id, VagaDtos.VagaPedido pedido) {
        Vaga vaga = obterDaEmpresa(id);
        vaga.atualizar(pedido.titulo(), pedido.descricao());
        vaga.substituirRequisitos(paraNovos(pedido.requisitos()));
        return resposta(vagas.saveAndFlush(vaga));
    }

    @Transactional
    public VagaDtos.VagaResposta fechar(UUID id) {
        Vaga vaga = obterDaEmpresa(id);
        vaga.fechar();
        return resposta(vaga);
    }

    public String linkPublico(Vaga vaga) {
        return frontendUrl + "/vagas/" + vaga.getTokenPublico();
    }

    private VagaDtos.VagaResposta resposta(Vaga v) {
        return new VagaDtos.VagaResposta(v.getId(), v.getTitulo(), v.getDescricao(), v.getEstado(), linkPublico(v),
                v.getCriadaEm(), v.getRequisitos().stream().map(VagaDtos.RequisitoResposta::de).toList());
    }

    private static List<Vaga.NovoRequisito> paraNovos(List<VagaDtos.RequisitoPedido> pedidos) {
        return pedidos.stream()
                .map(p -> new Vaga.NovoRequisito(p.texto(), p.tipo(), p.pesoOuOmissao()))
                .toList();
    }
}
