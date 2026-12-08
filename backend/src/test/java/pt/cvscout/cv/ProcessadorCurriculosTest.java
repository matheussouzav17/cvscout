package pt.cvscout.cv;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.cvscout.IntegrationTest;
import pt.cvscout.TestAuth;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.OrigemCurriculo;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class ProcessadorCurriculosTest extends IntegrationTest {

    /** Resposta da LLM falsa com as competências dadas (JSON válido para o CvExtractor). */
    public static String jsonCom(String... competencias) {
        String lista = competencias.length == 0 ? "" : "\"" + String.join("\",\"", competencias) + "\"";
        return """
                {"nome":"X","email":null,"telefone":null,
                 "experiencias":[{"empresa":"Empresa Ficticia","cargo":"Programador","inicio":"2023-01","fim":null,"descricao":"APIs"}],
                 "formacoes":[{"instituicao":"Uni","curso":"Informatica","grau":"Licenciatura","anoFim":2022}],
                 "competencias":[%s],
                 "idiomas":[{"nome":"Inglês","nivel":"B2"}]}
                """.formatted(lista);
    }

    @Autowired
    RececaoCurriculos rececao;

    @Autowired
    ProcessadorCurriculos processador;

    @Autowired
    JdbcTemplate jdbc;

    UUID empresaId;

    @BeforeEach
    void empresa() throws Exception {
        empresaId = UUID.fromString(TestAuth.claim(TestAuth.registar(mvc, "Empresa CV"), "empresaId"));
        // Isola cada teste: só os currículos desta empresa ficam pendentes.
        jdbc.update("UPDATE curriculo SET estado = 'ERRO' WHERE estado = 'PENDENTE'");
    }

    private String estado(UUID candidatoId) {
        return jdbc.queryForObject(
                "SELECT estado FROM curriculo WHERE candidato_id = ? ORDER BY criado_em DESC LIMIT 1",
                String.class, candidatoId);
    }

    @Test
    void pendenteViraProcessadoComCompetenciasNormalizadas() {
        Candidato c = rececao.receber(empresaId, "Ana", "ana@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);
        llm.responder(jsonCom("Java", "Node.js"));

        assertThat(processador.processarPendentes()).isEqualTo(1);

        assertThat(estado(c.getId())).isEqualTo("PROCESSADO");
        assertThat(jdbc.queryForList("SELECT nome_normalizado FROM competencia WHERE candidato_id = ?",
                String.class, c.getId())).containsExactlyInAnyOrder("java", "nodejs");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM experiencia WHERE candidato_id = ?",
                Integer.class, c.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT nivel FROM idioma WHERE candidato_id = ?",
                String.class, c.getId())).isEqualTo("B2");
        assertThat(jdbc.queryForObject("SELECT dados->'competencias'->>0 FROM curriculo WHERE candidato_id = ?",
                String.class, c.getId())).isEqualTo("Java");
    }

    @Test
    void pdfSemTextoFicaEmErroSemBloquearOutros() {
        Candidato digitalizado = rececao.receber(empresaId, "Bruno", "bruno@exemplo.pt", TestPdfs.soImagem(),
                OrigemCurriculo.UPLOAD, null, null);
        Candidato normal = rececao.receber(empresaId, "Carla", "carla@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);
        llm.responder(jsonCom("SQL"));

        assertThat(processador.processarPendentes()).isEqualTo(2);

        assertThat(estado(digitalizado.getId())).isEqualTo("ERRO");
        assertThat(jdbc.queryForObject("SELECT erro_mensagem FROM curriculo WHERE candidato_id = ?",
                String.class, digitalizado.getId())).isEqualTo("PDF sem texto (possivelmente digitalizado)");
        assertThat(estado(normal.getId())).isEqualTo("PROCESSADO");
    }

    @Test
    void extracaoFalhadaFicaEmErroComMensagemLegivel() {
        Candidato c = rececao.receber(empresaId, "Dina", "dina@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);
        llm.responder("lixo").responder("lixo");

        processador.processarPendentes();

        assertThat(estado(c.getId())).isEqualTo("ERRO");
        assertThat(jdbc.queryForObject("SELECT erro_mensagem FROM curriculo WHERE candidato_id = ?",
                String.class, c.getId())).isEqualTo("Não foi possível ler o currículo automaticamente");
    }

    @Test
    void mesmoEmailReutilizaCandidato() {
        Candidato primeiro = rececao.receber(empresaId, "Eva", "eva@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);
        Candidato segundo = rececao.receber(empresaId, "Eva Silva", "EVA@Exemplo.pt ", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);
        llm.responder(jsonCom("Java")).responder(jsonCom("Python", "Django"));

        processador.processarPendentes();

        assertThat(segundo.getId()).isEqualTo(primeiro.getId());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM candidato WHERE empresa_id = ?",
                Integer.class, empresaId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM curriculo WHERE candidato_id = ?",
                Integer.class, primeiro.getId())).isEqualTo(2);
        assertThat(jdbc.queryForList("SELECT nome_normalizado FROM competencia WHERE candidato_id = ?",
                String.class, primeiro.getId())).containsExactlyInAnyOrder("python", "django");
    }

    @Test
    void mesmoEmailEmEmpresasDiferentesSaoCandidatosDiferentes() throws Exception {
        UUID outraEmpresa = UUID.fromString(TestAuth.claim(TestAuth.registar(mvc, "Outra"), "empresaId"));

        Candidato a = rececao.receber(empresaId, "Rui", "rui@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);
        Candidato b = rececao.receber(outraEmpresa, "Rui", "rui@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);

        assertThat(a.getId()).isNotEqualTo(b.getId());
    }

    @Test
    void ficheiroFalsoERecusadoNaRececao() {
        assertThatThrownBy(() -> rececao.receber(empresaId, "Zé", "ze@exemplo.pt", TestPdfs.falso(),
                OrigemCurriculo.UPLOAD, null, null))
                .isInstanceOf(PdfInvalidoException.class);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM candidato WHERE empresa_id = ?",
                Integer.class, empresaId)).isZero();
    }

    // --- Revisão final, C1: nenhum CV pode bloquear a fila ---

    private Candidato pendente(String nome) {
        return rececao.receber(empresaId, nome, nome.toLowerCase() + "-" + UUID.randomUUID() + "@exemplo.pt",
                TestPdfs.cvNormal(), OrigemCurriculo.UPLOAD, null, null);
    }

    @Test
    void respostaNulaDaLlmFicaEmErroSemBloquear() {
        Candidato nulo = pendente("Nulo");
        Candidato seguinte = pendente("Seguinte");
        llm.responderNulo().responderNulo().responder(jsonCom("java"));

        processador.processarPendentes();

        assertThat(estado(nulo.getId())).isEqualTo("ERRO");
        assertThat(estado(seguinte.getId())).isEqualTo("PROCESSADO");
    }

    @Test
    void erroInesperadoNaoBloqueiaAFila() {
        Candidato inesperado = pendente("Inesperado");
        Candidato seguinte = pendente("Seguinte");
        llm.falharInesperadamente().responder(jsonCom("java"));

        processador.processarPendentes();

        assertThat(estado(inesperado.getId())).isEqualTo("ERRO");
        assertThat(jdbc.queryForObject("SELECT erro_mensagem FROM curriculo WHERE candidato_id = ?",
                String.class, inesperado.getId())).isEqualTo("Não foi possível ler o currículo automaticamente");
        assertThat(estado(seguinte.getId())).isEqualTo("PROCESSADO");
    }

    @Test
    void falhaAoGravarNaBaseDeDadosNaoBloqueiaAFila() {
        Candidato rebenta = pendente("Rebenta");
        Candidato seguinte = pendente("Seguinte");
        llm.responder(jsonCom("rebenta-no-commit")).responder(jsonCom("java"));
        jdbc.execute("ALTER TABLE competencia ADD CONSTRAINT teste_falha CHECK (nome <> 'rebenta-no-commit')");
        try {
            processador.processarPendentes();
        } finally {
            jdbc.execute("ALTER TABLE competencia DROP CONSTRAINT teste_falha");
        }

        assertThat(estado(rebenta.getId())).isEqualTo("ERRO");
        assertThat(estado(seguinte.getId())).isEqualTo("PROCESSADO");
    }

    @Test
    void caracterNulECamposLongosSaoLimpos() {
        Candidato c = pendente("Limpo");
        String longa = "x".repeat(250);
        llm.responder(jsonCom("Ja\\u0000va", longa).replace("\"APIs\"", "\"APIs\\u0000REST\""));

        processador.processarPendentes();

        assertThat(estado(c.getId())).isEqualTo("PROCESSADO");
        assertThat(jdbc.queryForList("SELECT nome FROM competencia WHERE candidato_id = ? ORDER BY length(nome)",
                String.class, c.getId())).containsExactly("Java", "x".repeat(200));
        assertThat(jdbc.queryForObject("SELECT descricao FROM experiencia WHERE candidato_id = ?",
                String.class, c.getId())).isEqualTo("APIsREST");
    }

    @Test
    void candidatoNovoTemExpiracaoETokenDeRemocao() {
        Candidato c = rececao.receber(empresaId, "Ivo", "ivo@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.LINK, null, "texto do consentimento");

        assertThat(c.getTokenRemocao()).isNotBlank();
        assertThat(c.getConsentimentoEm()).isNotNull();
        assertThat(c.getExpiraEm()).isAfter(java.time.Instant.now().plus(java.time.Duration.ofDays(360)));
    }
}
