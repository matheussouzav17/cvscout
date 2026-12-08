package pt.cvscout.cv;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import pt.cvscout.candidato.Competencia;
import pt.cvscout.candidato.Curriculo;
import pt.cvscout.candidato.CurriculoRepository;
import pt.cvscout.candidato.Experiencia;
import pt.cvscout.candidato.Formacao;
import pt.cvscout.candidato.Idioma;
import pt.cvscout.candidato.CompetenciaRepository;
import pt.cvscout.candidato.ExperienciaRepository;
import pt.cvscout.candidato.FormacaoRepository;
import pt.cvscout.candidato.IdiomaRepository;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Processa currículos PENDENTES em segundo plano: PDF → texto → LLM → dados normalizados. */
@Service
public class ProcessadorCurriculos {

    static final int LOTE = 5;
    static final String MENSAGEM_FALHA = "Não foi possível ler o currículo automaticamente";
    private static final Logger log = LoggerFactory.getLogger(ProcessadorCurriculos.class);

    private final CurriculoRepository curriculos;
    private final ExperienciaRepository experiencias;
    private final FormacaoRepository formacoes;
    private final CompetenciaRepository competencias;
    private final IdiomaRepository idiomas;
    private final CvExtractor extractor;
    private final JsonMapper json;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    public ProcessadorCurriculos(CurriculoRepository curriculos, ExperienciaRepository experiencias,
                                 FormacaoRepository formacoes, CompetenciaRepository competencias,
                                 IdiomaRepository idiomas, CvExtractor extractor, JsonMapper json,
                                 TransactionTemplate tx, JdbcTemplate jdbc) {
        this.curriculos = curriculos;
        this.experiencias = experiencias;
        this.formacoes = formacoes;
        this.competencias = competencias;
        this.idiomas = idiomas;
        this.extractor = extractor;
        this.json = json;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${cvscout.processamento.intervalo-ms:5000}")
    public void agendado() {
        processarPendentes();
    }

    /** Processa até {@value #LOTE} currículos, cada um na sua transação. Devolve quantos processou. */
    public int processarPendentes() {
        int processados = 0;
        while (processados < LOTE) {
            AtomicReference<UUID> atual = new AtomicReference<>();
            try {
                Boolean houve = tx.execute(status -> {
                    Optional<UUID> id = curriculos.bloquearProximoPendente();
                    id.ifPresent(i -> {
                        atual.set(i);
                        processar(i);
                    });
                    return id.isPresent();
                });
                if (!Boolean.TRUE.equals(houve)) {
                    break;
                }
            } catch (RuntimeException e) {
                // Qualquer falha imprevista (incluindo ao gravar, no commit) desfaz a transação. Marca o CV como
                // ERRO numa transação nova para que nunca volte a ser escolhido e não bloqueie a fila.
                if (atual.get() == null) {
                    throw e;
                }
                log.error("Falha inesperada ao processar o currículo {}", atual.get(), e);
                marcarErroIsolado(atual.get());
            }
            processados++;
        }
        return processados;
    }

    private void marcarErroIsolado(UUID curriculoId) {
        tx.executeWithoutResult(status -> jdbc.update(
                "UPDATE curriculo SET estado = 'ERRO', erro_mensagem = ? WHERE id = ? AND estado = 'PENDENTE'",
                MENSAGEM_FALHA, curriculoId));
    }

    /** Erros esperados ficam registados no próprio CV; os imprevistos sobem para {@link #processarPendentes()}. */
    private void processar(UUID curriculoId) {
        Curriculo curriculo = curriculos.findById(curriculoId).orElseThrow();
        String texto;
        CvDados dados;
        try {
            texto = PdfTexto.extrair(curriculo.getFicheiro());
            dados = extractor.extrair(texto);
        } catch (PdfInvalidoException e) {
            curriculo.marcarErro(e.getMessage());
            return;
        } catch (ExtracaoInvalidaException e) {
            log.warn("Extração falhou para o currículo {}", curriculoId);
            curriculo.marcarErro(e.getMessage());
            return;
        }
        substituirPerfil(curriculo.getCandidatoId(), dados);
        if (dados.telefone() != null && !dados.telefone().isBlank()) {
            jdbc.update("UPDATE candidato SET telefone = ? WHERE id = ?", dados.telefone(), curriculo.getCandidatoId());
        }
        curriculo.marcarProcessado(texto, json.writeValueAsString(dados));
    }

    /** O perfil pesquisável do candidato passa a ser o do currículo mais recente. */
    private void substituirPerfil(UUID candidatoId, CvDados dados) {
        experiencias.apagarDoCandidato(candidatoId);
        formacoes.apagarDoCandidato(candidatoId);
        competencias.apagarDoCandidato(candidatoId);
        idiomas.apagarDoCandidato(candidatoId);
        dados.experiencias().forEach(e -> experiencias.save(new Experiencia(candidatoId, e.empresa(), e.cargo(),
                dia1(e.inicio()), dia1(e.fim()), e.descricao())));
        dados.formacoes().forEach(f -> formacoes.save(new Formacao(candidatoId, f.instituicao(), f.curso(),
                f.grau(), f.anoFim())));
        dados.competencias().stream().distinct()
                .forEach(c -> competencias.save(new Competencia(candidatoId, c)));
        dados.idiomas().forEach(i -> idiomas.save(new Idioma(candidatoId, i.nome(), i.nivel())));
    }

    private static LocalDate dia1(YearMonth mes) {
        return mes == null ? null : mes.atDay(1);
    }
}
