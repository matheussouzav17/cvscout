package pt.cvscout.rgpd;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.cvscout.IntegrationTest;
import pt.cvscout.TestAuth;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.OrigemCurriculo;
import pt.cvscout.cv.ProcessadorCurriculos;
import pt.cvscout.cv.ProcessadorCurriculosTest;
import pt.cvscout.cv.RececaoCurriculos;
import pt.cvscout.cv.TestPdfs;
import pt.cvscout.ranking.AvaliadorTest;
import pt.cvscout.vaga.VagaTest;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RgpdTest extends IntegrationTest {

    static final String[] TABELAS_DO_CANDIDATO = {
            "curriculo", "experiencia", "formacao", "competencia", "idioma", "avaliacao", "decisao"};

    @Autowired
    RececaoCurriculos rececao;

    @Autowired
    ProcessadorCurriculos processador;

    @Autowired
    RetencaoJob retencao;

    @Autowired
    JdbcTemplate jdbc;

    String token;
    UUID empresaId;

    @BeforeEach
    void empresa() throws Exception {
        token = TestAuth.registar(mvc, "Empresa RGPD");
        empresaId = UUID.fromString(TestAuth.claim(token, "empresaId"));
        jdbc.update("UPDATE curriculo SET estado = 'ERRO' WHERE estado = 'PENDENTE'");
    }

    /** Candidato com CV processado, avaliação e decisão numa vaga: dados em todas as tabelas. */
    Candidato candidatoCompleto(String nome) throws Exception {
        Candidato c = rececao.receber(empresaId, nome, nome.toLowerCase() + "-" + UUID.randomUUID() + "@exemplo.pt",
                TestPdfs.cvNormal(), OrigemCurriculo.LINK, null, "consentimento");
        llm.responder(ProcessadorCurriculosTest.jsonCom("java"));
        processador.processarPendentes();
        String vagaId = VagaTest.criarVaga(mvc, token, VagaTest.VAGA_JSON);
        // O ranking da vaga nova avalia todos os candidatos da empresa: uma resposta por candidato.
        int naEmpresa = jdbc.queryForObject("SELECT count(*) FROM candidato WHERE empresa_id = ?", Integer.class, empresaId);
        for (int i = 0; i < naEmpresa; i++) {
            llm.responder(AvaliadorTest.resposta(80, "ok"));
        }
        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", TestAuth.bearer(token)));
        mvc.perform(put("/api/vagas/" + vagaId + "/candidatos/" + c.getId() + "/decisao")
                        .header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"AVANCA\"}"))
                .andExpect(status().isOk());
        return c;
    }

    private void assertSemDados(UUID candidatoId) {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM candidato WHERE id = ?", Integer.class, candidatoId)).isZero();
        for (String tabela : TABELAS_DO_CANDIDATO) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + tabela + " WHERE candidato_id = ?",
                    Integer.class, candidatoId)).as(tabela).isZero();
        }
    }

    @Test
    void expiradosSaoApagadosComTudo() throws Exception {
        Candidato expirado = candidatoCompleto("Expirado");
        Candidato atual = candidatoCompleto("Atual");
        for (String tabela : TABELAS_DO_CANDIDATO) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + tabela + " WHERE candidato_id = ?",
                    Integer.class, expirado.getId())).as(tabela).isPositive();
        }
        jdbc.update("UPDATE candidato SET expira_em = now() - interval '1 day' WHERE id = ?", expirado.getId());

        assertThat(retencao.apagarExpirados(Instant.now())).isEqualTo(1);

        assertSemDados(expirado.getId());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM candidato WHERE id = ?", Integer.class, atual.getId()))
                .isEqualTo(1);
    }

    @Test
    void pedidoDeRemocaoApaga() throws Exception {
        Candidato c = candidatoCompleto("Remover");

        mvc.perform(post("/api/publico/remocao/" + c.getTokenRemocao()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Os seus dados foram apagados."));

        assertSemDados(c.getId());
    }

    @Test
    void tokenDesconhecidoDa404() throws Exception {
        mvc.perform(post("/api/publico/remocao/token-que-nao-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("pedido_invalido"));
    }

    @Test
    void adminVeEAlteraDefinicoes() throws Exception {
        mvc.perform(get("/api/empresa").header("Authorization", TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Empresa RGPD"))
                .andExpect(jsonPath("$.retencaoMeses").value(12));

        mvc.perform(put("/api/empresa").header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Nova\",\"retencaoMeses\":6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retencaoMeses").value(6));
    }

    @Test
    void retencaoForaDoIntervaloDa400() throws Exception {
        mvc.perform(put("/api/empresa").header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"X\",\"retencaoMeses\":37}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/empresa").header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"X\",\"retencaoMeses\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void recrutadorNaoAlteraRetencao() throws Exception {
        String email = "rec-" + UUID.randomUUID() + "@exemplo.pt";
        mvc.perform(post("/api/utilizadores").header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Rui\",\"email\":\"%s\",\"password\":\"segredo123\",\"papel\":\"RECRUTADOR\"}"
                                .formatted(email)))
                .andExpect(status().isCreated());
        String recrutador = TestAuth.login(mvc, email, "segredo123");

        mvc.perform(put("/api/empresa").header("Authorization", TestAuth.bearer(recrutador))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"X\",\"retencaoMeses\":6}"))
                .andExpect(status().isForbidden());
    }
}
