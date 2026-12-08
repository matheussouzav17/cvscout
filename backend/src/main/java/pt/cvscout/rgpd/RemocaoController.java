package pt.cvscout.rgpd;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.CandidatoRepository;
import pt.cvscout.comum.NaoEncontradoException;
import pt.cvscout.publico.PublicoDtos;

/** O candidato apaga os próprios dados com o link recebido por e-mail (direito ao apagamento, RGPD art. 17.º). */
@RestController
public class RemocaoController {

    private final CandidatoRepository candidatos;

    public RemocaoController(CandidatoRepository candidatos) {
        this.candidatos = candidatos;
    }

    @PostMapping("/api/publico/remocao/{token}")
    @Transactional
    public PublicoDtos.Mensagem remover(@PathVariable String token) {
        Candidato c = candidatos.findByTokenRemocao(token)
                .orElseThrow(() -> new NaoEncontradoException("pedido_invalido"));
        // As tabelas dependentes têm ON DELETE CASCADE: currículos, perfil, avaliações e decisões vão junto.
        candidatos.delete(c);
        candidatos.flush();
        return new PublicoDtos.Mensagem("Os seus dados foram apagados.");
    }
}
