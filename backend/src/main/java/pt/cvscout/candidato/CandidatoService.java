package pt.cvscout.candidato;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.cvscout.auth.TenantContext;
import pt.cvscout.comum.NaoEncontradoException;
import pt.cvscout.comum.Normalizador;
import pt.cvscout.ranking.AvaliacaoRepository;
import pt.cvscout.vaga.Vaga;
import pt.cvscout.vaga.VagaRepository;
import pt.cvscout.vaga.VagaService;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Perfil, pesquisa, decisões e painel — tudo limitado à empresa do utilizador autenticado. */
@Service
public class CandidatoService {

    static final int TAMANHO_PAGINA = 20;

    /** Período de uma experiência; {@code fim} nulo = emprego atual. */
    public record Periodo(LocalDate inicio, LocalDate fim) {
    }

    private final CandidatoRepository candidatos;
    private final CurriculoRepository curriculos;
    private final ExperienciaRepository experiencias;
    private final FormacaoRepository formacoes;
    private final CompetenciaRepository competencias;
    private final IdiomaRepository idiomas;
    private final DecisaoRepository decisoes;
    private final AvaliacaoRepository avaliacoes;
    private final VagaService vagaService;
    private final VagaRepository vagas;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public CandidatoService(CandidatoRepository candidatos, CurriculoRepository curriculos,
                            ExperienciaRepository experiencias, FormacaoRepository formacoes,
                            CompetenciaRepository competencias, IdiomaRepository idiomas,
                            DecisaoRepository decisoes, AvaliacaoRepository avaliacoes, VagaService vagaService,
                            VagaRepository vagas, JdbcTemplate jdbc, Clock clock) {
        this.candidatos = candidatos;
        this.curriculos = curriculos;
        this.experiencias = experiencias;
        this.formacoes = formacoes;
        this.competencias = competencias;
        this.idiomas = idiomas;
        this.decisoes = decisoes;
        this.avaliacoes = avaliacoes;
        this.vagaService = vagaService;
        this.vagas = vagas;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Soma dos meses de todas as experiências (fim nulo = até {@code agora}), em anos completos. */
    public static int anosExperiencia(List<Periodo> periodos, YearMonth agora) {
        long meses = 0;
        for (Periodo p : periodos) {
            YearMonth inicio = YearMonth.from(p.inicio());
            YearMonth fim = p.fim() == null ? agora : YearMonth.from(p.fim());
            meses += Math.max(0, ChronoUnit.MONTHS.between(inicio, fim));
        }
        return (int) (meses / 12);
    }

    @Transactional(readOnly = true)
    public Candidato obterDaEmpresa(UUID candidatoId) {
        return candidatos.findByIdAndEmpresaId(candidatoId, TenantContext.empresaId())
                .orElseThrow(() -> new NaoEncontradoException("candidato_nao_encontrado"));
    }

    @Transactional
    public CandidatoDtos.DecisaoResposta decidir(UUID vagaId, UUID candidatoId, EstadoDecisao estado) {
        Vaga vaga = vagaService.obterDaEmpresa(vagaId);
        Candidato candidato = obterDaEmpresa(candidatoId);
        Decisao d = decisoes.findByVagaIdAndCandidatoId(vaga.getId(), candidato.getId())
                .orElseGet(() -> new Decisao(vaga.getEmpresaId(), vaga.getId(), candidato.getId()));
        d.decidir(estado, TenantContext.utilizadorId(), clock.instant());
        decisoes.save(d);
        return resposta(d);
    }

    @Transactional(readOnly = true)
    public CandidatoDtos.Pagina pesquisar(String competencia, String idioma, Integer minAnos, int pagina) {
        UUID empresaId = TenantContext.empresaId();
        StringBuilder sql = new StringBuilder("""
                SELECT c.id, c.nome, c.email, cu.estado
                FROM candidato c
                LEFT JOIN LATERAL (SELECT estado FROM curriculo WHERE candidato_id = c.id
                                   ORDER BY criado_em DESC LIMIT 1) cu ON true
                WHERE c.empresa_id = ?
                """);
        List<Object> params = new ArrayList<>(List.of(empresaId));
        if (competencia != null && !competencia.isBlank()) {
            sql.append(" AND EXISTS (SELECT 1 FROM competencia x WHERE x.candidato_id = c.id AND x.nome_normalizado = ?)");
            params.add(Normalizador.normalizar(competencia));
        }
        if (idioma != null && !idioma.isBlank()) {
            sql.append(" AND EXISTS (SELECT 1 FROM idioma x WHERE x.candidato_id = c.id AND x.nome_normalizado = ?)");
            params.add(Normalizador.normalizar(idioma));
        }
        sql.append(" ORDER BY c.nome, c.id");
        record Linha(UUID id, String nome, String email, String estado) {
        }
        List<Linha> linhas = jdbc.query(sql.toString(), (rs, i) -> new Linha(rs.getObject("id", UUID.class),
                rs.getString("nome"), rs.getString("email"), rs.getString("estado")), params.toArray());

        Map<UUID, List<Periodo>> periodos = periodosDaEmpresa(empresaId);
        Map<UUID, List<String>> nomesCompetencias = competenciasDaEmpresa(empresaId);
        YearMonth agora = YearMonth.now(clock);
        List<CandidatoDtos.ItemPesquisa> filtrados = linhas.stream()
                .map(l -> new CandidatoDtos.ItemPesquisa(l.id(), l.nome(), l.email(),
                        nomesCompetencias.getOrDefault(l.id(), List.of()),
                        anosExperiencia(periodos.getOrDefault(l.id(), List.of()), agora),
                        l.estado() == null ? null : EstadoCurriculo.valueOf(l.estado())))
                .filter(i -> minAnos == null || i.anosExperiencia() >= minAnos)
                .toList();

        int total = filtrados.size();
        int paginaValida = Math.max(0, pagina);
        int de = Math.min(total, paginaValida * TAMANHO_PAGINA);
        int ate = Math.min(total, de + TAMANHO_PAGINA);
        int totalPaginas = (total + TAMANHO_PAGINA - 1) / TAMANHO_PAGINA;
        return new CandidatoDtos.Pagina(filtrados.subList(de, ate), paginaValida, totalPaginas, total);
    }

    @Transactional(readOnly = true)
    public CandidatoDtos.Perfil perfil(UUID candidatoId) {
        Candidato c = obterDaEmpresa(candidatoId);
        List<Experiencia> exps = experiencias.findByCandidatoIdOrderByInicioDesc(c.getId());
        Map<UUID, String> titulos = vagas.findByEmpresaIdOrderByCriadaEmDesc(c.getEmpresaId()).stream()
                .collect(Collectors.toMap(Vaga::getId, Vaga::getTitulo));
        CandidatoDtos.UltimoCurriculo ultimo = curriculos.findFirstByCandidatoIdOrderByCriadoEmDesc(c.getId())
                .map(cu -> new CandidatoDtos.UltimoCurriculo(cu.getEstado(), cu.getErroMensagem(), cu.getOrigem(),
                        cu.getCriadoEm()))
                .orElse(null);
        return new CandidatoDtos.Perfil(c.getId(), c.getNome(), c.getEmail(), c.getTelefone(), c.getCriadoEm(),
                c.getExpiraEm(),
                anosExperiencia(exps.stream().map(e -> new Periodo(e.getInicio(), e.getFim())).toList(), YearMonth.now(clock)),
                exps.stream().map(e -> new CandidatoDtos.ExperienciaDto(e.getEmpresa(), e.getCargo(), mes(e.getInicio()),
                        mes(e.getFim()), e.getDescricao())).toList(),
                formacoes.findByCandidatoId(c.getId()).stream().map(f -> new CandidatoDtos.FormacaoDto(
                        f.getInstituicao(), f.getCurso(), f.getGrau(), f.getAnoFim())).toList(),
                competencias.findByCandidatoId(c.getId()).stream().map(Competencia::getNome).toList(),
                idiomas.findByCandidatoId(c.getId()).stream()
                        .map(i -> new CandidatoDtos.IdiomaDto(i.getNome(), i.getNivel())).toList(),
                avaliacoes.findByCandidatoId(c.getId()).stream()
                        .map(a -> new CandidatoDtos.AvaliacaoDto(a.getVagaId(), titulos.get(a.getVagaId()), a.getNota(),
                                a.getJustificacao(), a.getEstado(), a.getCriadaEm())).toList(),
                decisoes.findByCandidatoId(c.getId()).stream().map(CandidatoService::resposta).toList(),
                ultimo);
    }

    /** Bytes do currículo mais recente. */
    @Transactional(readOnly = true)
    public byte[] pdf(UUID candidatoId) {
        Candidato c = obterDaEmpresa(candidatoId);
        return curriculos.findFirstByCandidatoIdOrderByCriadoEmDesc(c.getId())
                .map(Curriculo::getFicheiro)
                .orElseThrow(() -> new NaoEncontradoException("curriculo_nao_encontrado"));
    }

    @Transactional(readOnly = true)
    public CandidatoDtos.Painel painel() {
        UUID empresaId = TenantContext.empresaId();
        Long vagasAbertas = jdbc.queryForObject(
                "SELECT count(*) FROM vaga WHERE empresa_id = ? AND estado = 'ABERTA'", Long.class, empresaId);
        Map<String, Long> porEstado = new HashMap<>();
        jdbc.query("""
                SELECT cu.estado, count(*) FROM candidato c
                LEFT JOIN LATERAL (SELECT estado FROM curriculo WHERE candidato_id = c.id
                                   ORDER BY criado_em DESC LIMIT 1) cu ON true
                WHERE c.empresa_id = ? GROUP BY cu.estado
                """, rs -> {
            porEstado.put(rs.getString(1), rs.getLong(2));
        }, empresaId);
        long total = porEstado.values().stream().mapToLong(Long::longValue).sum();
        return new CandidatoDtos.Painel(vagasAbertas == null ? 0 : vagasAbertas, total,
                porEstado.getOrDefault("PENDENTE", 0L), porEstado.getOrDefault("ERRO", 0L));
    }

    private Map<UUID, List<Periodo>> periodosDaEmpresa(UUID empresaId) {
        Map<UUID, List<Periodo>> mapa = new HashMap<>();
        jdbc.query("""
                SELECT e.candidato_id, e.inicio, e.fim FROM experiencia e
                JOIN candidato c ON c.id = e.candidato_id WHERE c.empresa_id = ?
                """, rs -> {
            mapa.computeIfAbsent(rs.getObject(1, UUID.class), k -> new ArrayList<>())
                    .add(new Periodo(rs.getObject(2, LocalDate.class), rs.getObject(3, LocalDate.class)));
        }, empresaId);
        return mapa;
    }

    private Map<UUID, List<String>> competenciasDaEmpresa(UUID empresaId) {
        Map<UUID, List<String>> mapa = new HashMap<>();
        jdbc.query("""
                SELECT co.candidato_id, co.nome FROM competencia co
                JOIN candidato c ON c.id = co.candidato_id WHERE c.empresa_id = ? ORDER BY co.nome
                """, rs -> {
            mapa.computeIfAbsent(rs.getObject(1, UUID.class), k -> new ArrayList<>()).add(rs.getString(2));
        }, empresaId);
        return mapa;
    }

    private static CandidatoDtos.DecisaoResposta resposta(Decisao d) {
        return new CandidatoDtos.DecisaoResposta(d.getVagaId(), d.getCandidatoId(), d.getEstado(), d.getAtualizadaEm());
    }

    private static String mes(LocalDate data) {
        return data == null ? null : YearMonth.from(data).toString();
    }
}
