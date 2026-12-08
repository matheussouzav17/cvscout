package pt.cvscout.cv;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

/** Processa currículos PENDENTES em segundo plano: PDF → texto → LLM → dados normalizados. */
@Service
public class ProcessadorCurriculos {

    static final int LOTE = 5;
    private static final Logger log = LoggerFactory.getLogger(ProcessadorCurriculos.class);

    private final CurriculoRepository curriculos;
    private final ExperienciaRepository experiencias;
    private final FormacaoRepository formacoes;
    private final CompetenciaRepository competencias;
    private final IdiomaRepository idiomas;
    private final CvExtractor extractor;
    private final JsonMapper json;
    private final TransactionTemplate tx;

    public ProcessadorCurriculos(CurriculoRepository curriculos, ExperienciaRepository experiencias,
                                 FormacaoRepository formacoes, CompetenciaRepository competencias,
                                 IdiomaRepository idiomas, CvExtractor extractor, JsonMapper json,
                                 TransactionTemplate tx) {
        this.curriculos = curriculos;
        this.experiencias = experiencias;
        this.formacoes = formacoes;
        this.competencias = competencias;
        this.idiomas = idiomas;
        this.extractor = extractor;
        this.json = json;
        this.tx = tx;
    }

    @Scheduled(fixedDelayString = "${cvscout.processamento.intervalo-ms:5000}")
    public void agendado() {
        processarPendentes();
    }

    /** Processa até {@value #LOTE} currículos, cada um na sua transação. Devolve quantos processou. */
    public int processarPendentes() {
        int processados = 0;
        while (processados < LOTE) {
            Boolean houve = tx.execute(status -> {
                Optional<UUID> id = curriculos.bloquearProximoPendente();
                id.ifPresent(this::processar);
                return id.isPresent();
            });
            if (!Boolean.TRUE.equals(houve)) {
                break;
            }
            processados++;
        }
        return processados;
    }

    private void processar(UUID curriculoId) {
        Curriculo curriculo = curriculos.findById(curriculoId).orElseThrow();
        try {
            String texto = PdfTexto.extrair(curriculo.getFicheiro());
            CvDados dados = extractor.extrair(texto);
            substituirPerfil(curriculo.getCandidatoId(), dados);
            curriculo.marcarProcessado(texto, json.writeValueAsString(dados));
        } catch (PdfInvalidoException e) {
            curriculo.marcarErro(e.getMessage());
        } catch (ExtracaoInvalidaException e) {
            log.warn("Extração falhou para o currículo {}: {}", curriculoId,
                    e.getCause() == null ? e.getMessage() : e.getCause().getMessage());
            curriculo.marcarErro(e.getMessage());
        }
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
