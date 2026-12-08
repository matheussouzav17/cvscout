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
