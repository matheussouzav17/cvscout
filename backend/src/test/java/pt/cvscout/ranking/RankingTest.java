package pt.cvscout.ranking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.cvscout.IntegrationTest;
import pt.cvscout.TestAuth;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.OrigemCurriculo;
import pt.cvscout.cv.ProcessadorCurriculos;
import pt.cvscout.cv.ProcessadorCurriculosTest;
import pt.cvscout.cv.RececaoCurriculos;
import pt.cvscout.cv.TestPdfs;
import pt.cvscout.vaga.VagaTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class RankingTest extends IntegrationTest {

    static final String VAGA_SO_JAVA = """
            {"titulo":"Programador Java","descricao":"x",
             "requisitos":[{"texto":"Java","tipo":"OBRIGATORIO","peso":3},{"texto":"Spring","tipo":"DESEJAVEL"}]}
            """;

    @Autowired
    RececaoCurriculos rececao;

    @Autowired
    ProcessadorCurriculos processador;

    @Autowired
    JdbcTemplate jdbc;

    String token;
    UUID empresaId;

    @BeforeEach
    void empresa() throws Exception {
        token = TestAuth.registar(mvc, "Empresa Ranking");
        empresaId = UUID.fromString(TestAuth.claim(token, "empresaId"));
        jdbc.update("UPDATE curriculo SET estado = 'ERRO' WHERE estado = 'PENDENTE'");
    }

    /** Cria um candidato da empresa com o CV já processado, com as competências dadas. */
    Candidato candidato(String nome, String... competencias) {
        Candidato c = rececao.receber(empresaId, nome, nome.toLowerCase().replace(' ', '.') + "@exemplo.pt",
                TestPdfs.cvNormal(), OrigemCurriculo.UPLOAD, null, null);
        llm.responder(ProcessadorCurriculosTest.jsonCom(competencias));
        assertThat(processador.processarPendentes()).isEqualTo(1);
        return c;
    }

    @Test
    void ordenaPorNotaESeparaQuemNaoCumpre() throws Exception {
        Candidato ana = candidato("Ana Sousa", "java", "sql");
        Candidato bruno = candidato("Bruno Lima", "Java");
        Candidato carla = candidato("Carla Dias", "python");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(70, "Ana")).responder(AvaliadorTest.resposta(90, "Bruno"));

        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avaliados", hasSize(2)))
                .andExpect(jsonPath("$.avaliados[0].candidatoId").value(bruno.getId().toString()))
                .andExpect(jsonPath("$.avaliados[0].nota").value(90))
                .andExpect(jsonPath("$.avaliados[0].decisao").value("EM_ANALISE"))
                .andExpect(jsonPath("$.avaliados[1].candidatoId").value(ana.getId().toString()))
                .andExpect(jsonPath("$.avaliados[1].nota").value(70))
                .andExpect(jsonPath("$.naoCumpremObrigatorios", hasSize(1)))
                .andExpect(jsonPath("$.naoCumpremObrigatorios[0].candidatoId").value(carla.getId().toString()))
                .andExpect(jsonPath("$.naoCumpremObrigatorios[0].emFalta[0]").value("Java"))
                .andExpect(jsonPath("$.pendentes").value(0))
                .andExpect(jsonPath("$.avisoIa").isNotEmpty());

        assertThat(llm.chamadas()).hasSize(2);
    }

    @Test
    void competenciaComAcentoEPontoCoincide() throws Exception {
        candidato("Duarte Reis", "nodejs");
        String vagaId = VagaTest.criarVaga(mvc, token, """
                {"titulo":"Node","descricao":"x",
                 "requisitos":[{"texto":"Node.js","tipo":"OBRIGATORIO"},{"texto":"INGLES","tipo":"OBRIGATORIO"}]}
                """);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(75, "ok"));

        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)))
                .andExpect(jsonPath("$.avaliados", hasSize(1)))
                .andExpect(jsonPath("$.naoCumpremObrigatorios", hasSize(0)));
    }

    @Test
    void segundoPedidoUsaCache() throws Exception {
        candidato("Eva Costa", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(80, "ok"));

        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)))
                .andExpect(jsonPath("$.avaliados[0].nota").value(80));
        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)))
                .andExpect(jsonPath("$.avaliados[0].nota").value(80));

        assertThat(llm.chamadas()).hasSize(1);
    }

    @Test
    void recalcularIgnoraCache() throws Exception {
        candidato("Filipa Neves", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(80, "ok")).responder(AvaliadorTest.resposta(60, "novo"));

        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)));
        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").param("recalcular", "true")
                        .header("Authorization", TestAuth.bearer(token)))
                .andExpect(jsonPath("$.avaliados[0].nota").value(60));
    }

    @Test
    void falhaDaIaNaoParteORanking() throws Exception {
        candidato("Gil Mota", "java");
        candidato("Helena Paz", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responder("lixo").responder("lixo").responder(AvaliadorTest.resposta(55, "ok"));

        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avaliados", hasSize(2)))
                .andExpect(jsonPath("$.avaliados[0].nota").value(55))
                .andExpect(jsonPath("$.avaliados[1].estado").value("ERRO"))
                .andExpect(jsonPath("$.avaliados[1].nota").doesNotExist());
    }

    @Test
    void perfilEnviadoNaoTemDadosPessoais() throws Exception {
        candidato("Ana Sousa", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        jdbc.update("UPDATE candidato SET telefone = '912345678' WHERE empresa_id = ?", empresaId);
        jdbc.update("UPDATE experiencia SET descricao = 'Ana Sousa liderou a equipa; contacto ana.sousa@exemplo.pt ou 912345678'"
                + " WHERE candidato_id IN (SELECT id FROM candidato WHERE empresa_id = ?)", empresaId);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(80, "ok"));

        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)))
                .andExpect(status().isOk());

        String enviado = llm.chamadas().get(0).conteudo();
        assertThat(enviado).doesNotContain("Ana Sousa", "ana.sousa@exemplo.pt", "912345678")
                .contains("[candidato]", "liderou a equipa");
    }

    @Test
    void avaliarAPedidoQuemNaoCumpre() throws Exception {
        Candidato ivo = candidato("Ivo Luz", "python");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(30, "sem Java"));

        mvc.perform(post("/api/vagas/" + vagaId + "/candidatos/" + ivo.getId() + "/avaliar")
                        .header("Authorization", TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value(30));
        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)))
                .andExpect(jsonPath("$.avaliados[0].candidatoId").value(ivo.getId().toString()))
                .andExpect(jsonPath("$.naoCumpremObrigatorios", hasSize(0)));
    }

    // --- Revisão final ---

    private org.springframework.test.web.servlet.ResultActions ranking(String vagaId) throws Exception {
        return mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)));
    }

    @Test
    void respostaNulaOuErroInesperadoNaoPartemORanking() throws Exception {
        candidato("Kiko Nulo", "java");
        candidato("Lia Erro", "java");
        candidato("Mia Ok", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responderNulo().responderNulo()
                .falharInesperadamente()
                .responder(AvaliadorTest.resposta(66, "ok"));

        ranking(vagaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avaliados", hasSize(3)))
                .andExpect(jsonPath("$.avaliados[0].nota").value(66))
                .andExpect(jsonPath("$.avaliados[1].estado").value("ERRO"))
                .andExpect(jsonPath("$.avaliados[2].estado").value("ERRO"));
    }

    @Test
    void novoRequisitoObrigatorioVoltaAAplicarOPreFiltro() throws Exception {
        Candidato c = candidato("Nuno Java", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(80, "ok"));
        ranking(vagaId).andExpect(jsonPath("$.avaliados", hasSize(1)));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/vagas/" + vagaId)
                        .header("Authorization", TestAuth.bearer(token))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Programador Java","descricao":"x",
                                 "requisitos":[{"texto":"Java","tipo":"OBRIGATORIO"},{"texto":"Kubernetes","tipo":"OBRIGATORIO"}]}
                                """))
                .andExpect(status().isOk());

        ranking(vagaId)
                .andExpect(jsonPath("$.avaliados", hasSize(0)))
                .andExpect(jsonPath("$.naoCumpremObrigatorios[0].candidatoId").value(c.getId().toString()))
                .andExpect(jsonPath("$.naoCumpremObrigatorios[0].emFalta[0]").value("Kubernetes"));
        assertThat(llm.chamadas()).hasSize(1);
    }

    @Test
    void comAIaIndisponivelParaDeChamarNoMesmoPedido() throws Exception {
        candidato("Olga Um", "java");
        candidato("Paulo Dois", "java");
        candidato("Quim Tres", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.falhar().falhar();

        ranking(vagaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avaliados", hasSize(1)))
                .andExpect(jsonPath("$.avaliados[0].estado").value("ERRO"))
                .andExpect(jsonPath("$.pendentes").value(2));
        assertThat(llm.chamadas()).hasSize(2);
    }

    @Test
    void telefoneDoCvEGuardadoENomeDoCvNaoChegaALlm() throws Exception {
        Candidato c = rececao.receber(empresaId, "Ana Sousa", "ana.s@exemplo.pt", TestPdfs.cvNormal(),
                OrigemCurriculo.UPLOAD, null, null);
        llm.responder(ProcessadorCurriculosTest.jsonCom("java")
                .replace("\"nome\":\"X\"", "\"nome\":\"Ana Maria Sousa\"")
                .replace("\"telefone\":null", "\"telefone\":\"+351 912 345 678\"")
                .replace("\"APIs\"", "\"Ana Maria Sousa (912 345 678) fez APIs\""));
        processador.processarPendentes();
        assertThat(jdbc.queryForObject("SELECT telefone FROM candidato WHERE id = ?", String.class, c.getId()))
                .isEqualTo("+351 912 345 678");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(80, "ok"));

        ranking(vagaId).andExpect(status().isOk());

        String enviado = llm.chamadas().get(0).conteudo();
        assertThat(enviado).doesNotContain("Maria", "Sousa", "912 345 678").contains("fez APIs");
    }

    @Test
    void preFiltroAceitaVariantesDaMesmaCompetencia() throws Exception {
        Candidato versao = candidato("Rita Versao", "Java 17", "Node JS");
        Candidato javascript = candidato("Sara Script", "JavaScript", "Node.js");
        String vagaId = VagaTest.criarVaga(mvc, token, """
                {"titulo":"Full stack","descricao":"x",
                 "requisitos":[{"texto":"Experiência com Java","tipo":"OBRIGATORIO"},
                               {"texto":"Node.js","tipo":"OBRIGATORIO"}]}
                """);
        llm.limpar();
        llm.responder(AvaliadorTest.resposta(70, "ok"));

        ranking(vagaId)
                .andExpect(jsonPath("$.avaliados", hasSize(1)))
                .andExpect(jsonPath("$.avaliados[0].candidatoId").value(versao.getId().toString()))
                .andExpect(jsonPath("$.naoCumpremObrigatorios[0].candidatoId").value(javascript.getId().toString()))
                .andExpect(jsonPath("$.naoCumpremObrigatorios[0].emFalta[0]").value("Experiência com Java"));
    }

    @Test
    void outraEmpresaDa404() throws Exception {
        Candidato c = candidato("Joana Sa", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VAGA_SO_JAVA);
        String outra = TestAuth.registar(mvc, "Outra Empresa");
        String vagaDaOutra = VagaTest.criarVaga(mvc, outra, VAGA_SO_JAVA);

        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(outra)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/vagas/" + vagaDaOutra + "/candidatos/" + c.getId() + "/avaliar")
                        .header("Authorization", TestAuth.bearer(outra)))
                .andExpect(status().isNotFound());
        assertThat(llm.chamadas()).hasSize(1); // só a extração do CV, nenhuma avaliação
    }
}
