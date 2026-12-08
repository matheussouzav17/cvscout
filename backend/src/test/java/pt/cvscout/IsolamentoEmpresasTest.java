package pt.cvscout;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.OrigemCurriculo;
import pt.cvscout.cv.ProcessadorCurriculos;
import pt.cvscout.cv.ProcessadorCurriculosTest;
import pt.cvscout.cv.RececaoCurriculos;
import pt.cvscout.cv.TestPdfs;
import pt.cvscout.ranking.AvaliadorTest;
import pt.cvscout.vaga.VagaTest;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O teste mais importante do projeto: a empresa B nunca lê, altera ou lista dados da empresa A.
 * Se for criada uma rota nova em /api sem entrar aqui, {@link #todosOsEndpointsEstaoCobertos()} falha.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsolamentoEmpresasTest extends IntegrationTest {

    /** Rotas com ids de outra empresa: têm de responder 404. */
    static final Set<String> COM_ID = Set.of(
            "GET /api/vagas/{id}",
            "PUT /api/vagas/{id}",
            "POST /api/vagas/{id}/fechar",
            "GET /api/vagas/{vagaId}/ranking",
            "POST /api/vagas/{vagaId}/candidatos/{candidatoId}/avaliar",
            "PUT /api/vagas/{vagaId}/candidatos/{candidatoId}/decisao",
            "GET /api/candidatos/{id}",
            "GET /api/candidatos/{id}/curriculo.pdf",
            "POST /api/candidatos/upload");

    /** Rotas sem id de recurso: só podem mostrar ou criar dados da própria empresa (verificado abaixo). */
    static final Set<String> SEM_ID = Set.of(
            "GET /api/vagas",
            "POST /api/vagas",
            "GET /api/candidatos",
            "GET /api/painel",
            "GET /api/empresa",
            "PUT /api/empresa",
            "POST /api/utilizadores");

    @Autowired
    RececaoCurriculos rececao;

    @Autowired
    ProcessadorCurriculos processador;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapeamentos;

    String tokenA;
    String tokenB;
    String vagaA;
    String vagaB;
    UUID candidatoA;
    boolean preparado;

    @BeforeEach
    void preparar() throws Exception {
        if (preparado) {
            return;
        }
        jdbc.update("UPDATE curriculo SET estado = 'ERRO' WHERE estado = 'PENDENTE'");
        tokenA = TestAuth.registar(mvc, "Empresa A");
        tokenB = TestAuth.registar(mvc, "Empresa B");
        vagaA = VagaTest.criarVaga(mvc, tokenA, VagaTest.VAGA_JSON);
        vagaB = VagaTest.criarVaga(mvc, tokenB, VagaTest.VAGA_JSON);
        UUID empresaA = UUID.fromString(TestAuth.claim(tokenA, "empresaId"));
        Candidato c = rececao.receber(empresaA, "Ana Sousa", "ana-" + UUID.randomUUID() + "@exemplo.pt",
                TestPdfs.cvNormal(), OrigemCurriculo.UPLOAD, null, null);
        candidatoA = c.getId();
        llm.responder(ProcessadorCurriculosTest.jsonCom("java"));
        processador.processarPendentes();
        llm.responder(AvaliadorTest.resposta(80, "ok"));
        mvc.perform(get("/api/vagas/" + vagaA + "/ranking").header("Authorization", TestAuth.bearer(tokenA)))
                .andExpect(jsonPath("$.avaliados", hasSize(1)));
        mvc.perform(put("/api/vagas/" + vagaA + "/candidatos/" + candidatoA + "/decisao")
                        .header("Authorization", TestAuth.bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"AVANCA\"}"))
                .andExpect(status().isOk());
        preparado = true;
    }

    /** Pedido da empresa B a cada rota COM_ID usando ids da empresa A. */
    Stream<String> rotasComId() {
        return COM_ID.stream().sorted();
    }

    private AbstractMockHttpServletRequestBuilder<?> pedido(String rota) {
        String a = candidatoA.toString();
        return switch (rota) {
            case "GET /api/vagas/{id}" -> get("/api/vagas/" + vagaA);
            case "PUT /api/vagas/{id}" -> put("/api/vagas/" + vagaA)
                    .contentType(MediaType.APPLICATION_JSON).content(VagaTest.VAGA_JSON);
            case "POST /api/vagas/{id}/fechar" -> post("/api/vagas/" + vagaA + "/fechar");
            case "GET /api/vagas/{vagaId}/ranking" -> get("/api/vagas/" + vagaA + "/ranking");
            // Vaga da própria B, candidato de A: o candidato também tem de estar protegido.
            case "POST /api/vagas/{vagaId}/candidatos/{candidatoId}/avaliar" ->
                    post("/api/vagas/" + vagaB + "/candidatos/" + a + "/avaliar");
            case "PUT /api/vagas/{vagaId}/candidatos/{candidatoId}/decisao" ->
                    put("/api/vagas/" + vagaB + "/candidatos/" + a + "/decisao")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"REJEITADO\"}");
            case "GET /api/candidatos/{id}" -> get("/api/candidatos/" + a);
            case "GET /api/candidatos/{id}/curriculo.pdf" -> get("/api/candidatos/" + a + "/curriculo.pdf");
            case "POST /api/candidatos/upload" -> multipart("/api/candidatos/upload")
                    .file(new MockMultipartFile("ficheiro", "cv.pdf", "application/pdf", TestPdfs.cvNormal()))
                    .param("nome", "X").param("email", "x-" + UUID.randomUUID() + "@exemplo.pt")
                    .param("vagaId", vagaA);
            default -> throw new IllegalArgumentException("Rota sem pedido de teste: " + rota);
        };
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rotasComId")
    void outraEmpresaRecebe404(String rota) throws Exception {
        mvc.perform(pedido(rota).header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(status().isNotFound());
    }

    @Test
    void dadosDeAFicamIntactos() throws Exception {
        rotasComId().forEach(rota -> {
            try {
                mvc.perform(pedido(rota).header("Authorization", TestAuth.bearer(tokenB)));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        mvc.perform(get("/api/vagas/" + vagaA).header("Authorization", TestAuth.bearer(tokenA)))
                .andExpect(jsonPath("$.estado").value("ABERTA"))
                .andExpect(jsonPath("$.titulo").value("Programador Júnior Java"));
        assertThat(jdbc.queryForObject("SELECT estado FROM decisao WHERE candidato_id = ?", String.class, candidatoA))
                .isEqualTo("AVANCA");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM curriculo WHERE vaga_id = ?::uuid", Integer.class, vagaA))
                .isZero();
    }

    @Test
    void listagensDeBNaoMostramDadosDeA() throws Exception {
        mvc.perform(get("/api/vagas").header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(vagaB));
        mvc.perform(get("/api/candidatos").header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
        mvc.perform(get("/api/painel").header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(jsonPath("$.vagasAbertas").value(1))
                .andExpect(jsonPath("$.candidatos").value(0));
        mvc.perform(get("/api/empresa").header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(jsonPath("$.nome").value("Empresa B"));
        mvc.perform(get("/api/vagas/" + vagaB + "/ranking").header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(jsonPath("$.avaliados", hasSize(0)))
                .andExpect(jsonPath("$.naoCumpremObrigatorios", hasSize(0)));
    }

    @Test
    void todosOsEndpointsEstaoCobertos() {
        Set<String> rotas = new TreeSet<>();
        mapeamentos.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().forEach(padrao -> {
            if (padrao.startsWith("/api/") && !padrao.startsWith("/api/auth/") && !padrao.startsWith("/api/publico/")) {
                info.getMethodsCondition().getMethods().forEach(m -> rotas.add(m.name() + " " + padrao));
            }
        }));

        Set<String> cobertas = new TreeSet<>(COM_ID);
        cobertas.addAll(SEM_ID);
        assertThat(rotas).as("rotas /api autenticadas sem teste de isolamento").isSubsetOf(cobertas);
        assertThat(cobertas).as("rotas listadas no teste que já não existem").isSubsetOf(rotas);
    }
}
