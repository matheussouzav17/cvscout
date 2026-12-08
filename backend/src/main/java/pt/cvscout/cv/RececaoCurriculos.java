package pt.cvscout.cv;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.CandidatoRepository;
import pt.cvscout.candidato.Curriculo;
import pt.cvscout.candidato.CurriculoRepository;
import pt.cvscout.candidato.OrigemCurriculo;
import pt.cvscout.empresa.EmpresaRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;

/** Entrada de currículos no sistema, qualquer que seja a origem (link público, upload, e-mail). */
@Service
public class RececaoCurriculos {

    private final CandidatoRepository candidatos;
    private final CurriculoRepository curriculos;
    private final EmpresaRepository empresas;
    private final Clock clock;

    public RececaoCurriculos(CandidatoRepository candidatos, CurriculoRepository curriculos,
                             EmpresaRepository empresas, Clock clock) {
        this.candidatos = candidatos;
        this.curriculos = curriculos;
        this.empresas = empresas;
        this.clock = clock;
    }

    /**
     * Valida o PDF, cria ou reutiliza o candidato (mesmo e-mail na mesma empresa) e guarda o currículo como PENDENTE.
     *
     * @param consentimentoTexto texto RGPD aceite pelo candidato; nulo quando é o recrutador a carregar o CV
     * @throws PdfInvalidoException se o ficheiro não for um PDF até 5 MB
     */
    @Transactional
    public Candidato receber(UUID empresaId, String nome, String email, byte[] pdf, OrigemCurriculo origem,
                             UUID vagaId, String consentimentoTexto) {
        PdfTexto.validar(pdf);
        Instant agora = clock.instant();
        Instant expiraEm = expiracao(empresaId, agora);
        String emailNormalizado = email.trim().toLowerCase(Locale.ROOT);

        Candidato candidato = candidatos.findByEmpresaIdAndEmail(empresaId, emailNormalizado)
                .map(c -> {
                    c.setNome(nome.trim());
                    c.renovarExpiracao(expiraEm);
                    return c;
                })
                .orElseGet(() -> candidatos.save(new Candidato(empresaId, nome.trim(), emailNormalizado, agora, expiraEm)));
        if (consentimentoTexto != null) {
            candidato.registarConsentimento(consentimentoTexto, agora);
        }
        curriculos.save(new Curriculo(candidato, vagaId, pdf, origem, agora));
        return candidato;
    }

    private Instant expiracao(UUID empresaId, Instant agora) {
        int meses = empresas.findById(empresaId).orElseThrow().getRetencaoMeses();
        return agora.atOffset(ZoneOffset.UTC).plusMonths(meses).toInstant();
    }
}
