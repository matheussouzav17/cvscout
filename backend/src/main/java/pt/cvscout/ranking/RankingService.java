package pt.cvscout.ranking;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import pt.cvscout.auth.TenantContext;
import pt.cvscout.candidato.CandidatoRepository;
import pt.cvscout.candidato.Decisao;
import pt.cvscout.candidato.DecisaoRepository;
import pt.cvscout.comum.ApiException;
import pt.cvscout.comum.NaoEncontradoException;
import pt.cvscout.rgpd.TextosLegais;
import pt.cvscout.vaga.Requisito;
import pt.cvscout.vaga.TipoRequisito;
import pt.cvscout.vaga.Vaga;
import pt.cvscout.vaga.VagaService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ranking de uma vaga: pré-filtro determinístico pelos requisitos obrigatórios e avaliação pela IA
 * de quem passa. O pré-filtro não elimina ninguém: quem não passa aparece em "naoCumpremObrigatorios".
 */
@Service
public class RankingService {

    static final int MAX_AVALIACOES_POR_PEDIDO = 50;
    static final String DECISAO_POR_OMISSAO = "EM_ANALISE";
    private static final TypeReference<List<String>> LISTA = new TypeReference<>() {
    };

    private final VagaService vagaService;
    private final CandidatoRepository candidatos;
    private final DecisaoRepository decisoesRepo;
    private final AvaliacaoRepository avaliacoes;
    private final PerfilAnonimoFactory perfis;
    private final Avaliador avaliador;
    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final Clock clock;
    private final String modelo;

    public RankingService(VagaService vagaService, CandidatoRepository candidatos, DecisaoRepository decisoesRepo,
                          AvaliacaoRepository avaliacoes,
                          PerfilAnonimoFactory perfis, Avaliador avaliador, JdbcTemplate jdbc, JsonMapper json,
                          Clock clock, @Value("${spring.ai.openai.chat.options.model:desconhecido}") String modelo) {
        this.vagaService = vagaService;
        this.candidatos = candidatos;
        this.decisoesRepo = decisoesRepo;
        this.avaliacoes = avaliacoes;
        this.perfis = perfis;
        this.avaliador = avaliador;
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
        this.modelo = modelo;
    }

    /** Candidato da empresa e o seu currículo mais recente. */
    record Linha(UUID candidatoId, String nome, UUID curriculoId, String estadoCurriculo) {
    }

    public RankingDtos.RankingResposta ranking(UUID vagaId, boolean recalcular) {
        Vaga vaga = vagaService.obterDaEmpresa(vagaId);
        List<Linha> linhas = candidatosDaEmpresa(vaga.getEmpresaId());
        List<Linha> processados = linhas.stream().filter(l -> "PROCESSADO".equals(l.estadoCurriculo())).toList();
        int pendentes = (int) linhas.stream().filter(l -> "PENDENTE".equals(l.estadoCurriculo())).count();
        int comErro = (int) linhas.stream().filter(l -> "ERRO".equals(l.estadoCurriculo())).count();

        Map<UUID, Set<String>> termos = termosNormalizados(vaga.getEmpresaId());
        Map<UUID, Avaliacao> existentes = avaliacoes.findByVagaId(vaga.getId()).stream()
                .collect(Collectors.toMap(Avaliacao::getCandidatoId, Function.identity()));
        Map<UUID, String> decisoes = decisoes(vaga.getId());

        List<RankingDtos.Avaliado> avaliados = new ArrayList<>();
        List<RankingDtos.NaoCumpre> naoCumprem = new ArrayList<>();
        int novas = 0;
        for (Linha l : processados) {
            Avaliacao existente = existentes.get(l.candidatoId());
            boolean valida = existente != null && valida(existente, l, vaga);
            List<String> emFalta = obrigatoriosEmFalta(vaga, termos.getOrDefault(l.candidatoId(), Set.of()));
            if (!emFalta.isEmpty() && existente == null) {
                naoCumprem.add(new RankingDtos.NaoCumpre(l.candidatoId(), l.nome(), emFalta));
                continue;
            }
            Avaliacao a = existente;
            if (!valida || recalcular) {
                if (novas >= MAX_AVALIACOES_POR_PEDIDO) {
                    pendentes++;
                    continue;
                }
                a = avaliarEGuardar(vaga, l, existente);
                novas++;
            }
            avaliados.add(item(a, l.nome(), decisoes.getOrDefault(l.candidatoId(), DECISAO_POR_OMISSAO)));
        }
        avaliados.sort(Comparator
                .comparing((RankingDtos.Avaliado a) -> a.estado() == EstadoAvaliacao.ERRO)
                .thenComparing(a -> a.nota() == null ? -1 : a.nota(), Comparator.reverseOrder())
                .thenComparing(RankingDtos.Avaliado::nome));
        return new RankingDtos.RankingResposta(avaliados, naoCumprem, pendentes, comErro, TextosLegais.AVISO_IA);
    }

    /** Avaliação pedida pelo recrutador para um candidato concreto (por exemplo, um que não cumpre os obrigatórios). */
    public RankingDtos.Avaliado avaliarCandidato(UUID vagaId, UUID candidatoId) {
        Vaga vaga = vagaService.obterDaEmpresa(vagaId);
        candidatos.findByIdAndEmpresaId(candidatoId, TenantContext.empresaId())
                .orElseThrow(() -> new NaoEncontradoException("candidato_nao_encontrado"));
        Linha l = candidatosDaEmpresa(vaga.getEmpresaId()).stream()
                .filter(x -> x.candidatoId().equals(candidatoId))
                .findFirst().orElseThrow(() -> new NaoEncontradoException("candidato_nao_encontrado"));
        if (!"PROCESSADO".equals(l.estadoCurriculo())) {
            throw new ApiException(HttpStatus.CONFLICT, "curriculo_nao_processado",
                    "O currículo deste candidato ainda não foi lido.");
        }
        Avaliacao a = avaliarEGuardar(vaga, l, avaliacoes.findByVagaIdAndCandidatoId(vagaId, candidatoId).orElse(null));
        return item(a, l.nome(), decisoes(vagaId).getOrDefault(candidatoId, DECISAO_POR_OMISSAO));
    }

    private boolean valida(Avaliacao a, Linha l, Vaga vaga) {
        return a.getEstado() == EstadoAvaliacao.OK
                && a.getCurriculoId().equals(l.curriculoId())
                && !a.getCriadaEm().isBefore(vaga.getAtualizadaEm());
    }

    private Avaliacao avaliarEGuardar(Vaga vaga, Linha l, Avaliacao existente) {
        Avaliacao a = existente != null ? existente : new Avaliacao(vaga.getEmpresaId(), vaga.getId(), l.candidatoId());
        try {
            ResultadoAvaliacao r = avaliador.avaliar(perfis.criar(l.candidatoId()), vaga);
            a.registar(l.curriculoId(), EstadoAvaliacao.OK, r.nota(), r.justificacao(),
                    json.writeValueAsString(r.cumpridos()), json.writeValueAsString(r.emFalta()), modelo, clock.instant());
        } catch (AvaliacaoInvalidaException e) {
            a.registar(l.curriculoId(), EstadoAvaliacao.ERRO, null, e.getMessage(), "[]", "[]", modelo, clock.instant());
        }
        return avaliacoes.save(a);
    }

    private RankingDtos.Avaliado item(Avaliacao a, String nome, String decisao) {
        return new RankingDtos.Avaliado(a.getCandidatoId(), nome, a.getNota(), a.getJustificacao(),
                json.readValue(a.getCumpridos(), LISTA), json.readValue(a.getEmFalta(), LISTA), a.getEstado(), decisao);
    }

    private static List<String> obrigatoriosEmFalta(Vaga vaga, Set<String> termos) {
        return vaga.getRequisitos().stream()
                .filter(r -> r.getTipo() == TipoRequisito.OBRIGATORIO)
                .filter(r -> !termos.contains(r.getTextoNormalizado()))
                .map(Requisito::getTexto)
                .toList();
    }

    private List<Linha> candidatosDaEmpresa(UUID empresaId) {
        return jdbc.query("""
                SELECT c.id, c.nome, cu.id AS curriculo_id, cu.estado
                FROM candidato c
                JOIN LATERAL (SELECT id, estado FROM curriculo WHERE candidato_id = c.id
                              ORDER BY criado_em DESC LIMIT 1) cu ON true
                WHERE c.empresa_id = ?
                ORDER BY c.criado_em, c.id
                """, (rs, i) -> new Linha(rs.getObject("id", UUID.class), rs.getString("nome"),
                rs.getObject("curriculo_id", UUID.class), rs.getString("estado")), empresaId);
    }

    /** Competências e idiomas normalizados de cada candidato da empresa (base do pré-filtro). */
    private Map<UUID, Set<String>> termosNormalizados(UUID empresaId) {
        Map<UUID, Set<String>> termos = new HashMap<>();
        jdbc.query("""
                SELECT co.candidato_id, co.nome_normalizado FROM competencia co
                JOIN candidato c ON c.id = co.candidato_id WHERE c.empresa_id = ?
                UNION ALL
                SELECT i.candidato_id, i.nome_normalizado FROM idioma i
                JOIN candidato c ON c.id = i.candidato_id WHERE c.empresa_id = ?
                """, rs -> {
            termos.computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashSet<>()).add(rs.getString(2));
        }, empresaId, empresaId);
        return termos;
    }

    /** Decisões do recrutador para a vaga, por candidato. */
    Map<UUID, String> decisoes(UUID vagaId) {
        return decisoesRepo.findByVagaId(vagaId).stream()
                .collect(Collectors.toMap(Decisao::getCandidatoId, d -> d.getEstado().name()));
    }
}
