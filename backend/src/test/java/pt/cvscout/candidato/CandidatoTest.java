package pt.cvscout.candidato;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.cvscout.IntegrationTest;
import pt.cvscout.TestAuth;
import pt.cvscout.cv.ProcessadorCurriculos;
import pt.cvscout.cv.ProcessadorCurriculosTest;
import pt.cvscout.cv.RececaoCurriculos;
import pt.cvscout.cv.TestPdfs;
import pt.cvscout.ranking.AvaliadorTest;
import pt.cvscout.vaga.VagaTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CandidatoTest extends IntegrationTest {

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
        token = TestAuth.registar(mvc, "Empresa Perfil");
        empresaId = UUID.fromString(TestAuth.claim(token, "empresaId"));
        jdbc.update("UPDATE curriculo SET estado = 'ERRO' WHERE estado = 'PENDENTE'");
    }

    Candidato processado(String nome, String... competencias) {
        Candidato c = rececao.receber(empresaId, nome, nome.toLowerCase().replace(' ', '.') + "@exemplo.pt",
                TestPdfs.cvNormal(), OrigemCurriculo.UPLOAD, null, null);
        llm.responder(ProcessadorCurriculosTest.jsonCom(competencias));
        processador.processarPendentes();
        return c;
    }

    private String auth() {
        return TestAuth.bearer(token);
    }

    @Test
    void decisaoGravaQuemDecidiuEApareceNoRanking() throws Exception {
        Candidato c = processado("Ana Sousa", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VagaTest.VAGA_JSON);

        mvc.perform(put("/api/vagas/" + vagaId + "/candidatos/" + c.getId() + "/decisao").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"AVANCA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("AVANCA"));

        assertThat(jdbc.queryForObject("SELECT utilizador_id::text FROM decisao WHERE candidato_id = ?",
                String.class, c.getId())).isEqualTo(TestAuth.claim(token, "sub"));

        llm.responder(AvaliadorTest.resposta(80, "ok"));
        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", auth()))
                .andExpect(jsonPath("$.avaliados[0].decisao").value("AVANCA"));
    }

    @Test
    void decisaoInvalidaDa400() throws Exception {
        Candidato c = processado("Bia Rocha", "java");
        String vagaId = VagaTest.criarVaga(mvc, token, VagaTest.VAGA_JSON);

        mvc.perform(put("/api/vagas/" + vagaId + "/candidatos/" + c.getId() + "/decisao").header("Authorization", auth())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CONTRATADO\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pesquisaPorCompetenciaNormalizada() throws Exception {
        Candidato java = processado("Carlos Java", "java");
        processado("Diana Python", "python");

        mvc.perform(get("/api/candidatos").param("competencia", "JAVA").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(java.getId().toString()))
                .andExpect(jsonPath("$.itens[0].competencias[0]").value("java"))
                .andExpect(jsonPath("$.itens[0].ultimoCurriculoEstado").value("PROCESSADO"))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void pesquisaPorIdiomaEAnosMinimos() throws Exception {
        processado("Elsa Lima", "java");

        mvc.perform(get("/api/candidatos").param("idioma", "ingles").header("Authorization", auth()))
                .andExpect(jsonPath("$.itens", hasSize(1)));
        mvc.perform(get("/api/candidatos").param("minAnosExperiencia", "50").header("Authorization", auth()))
                .andExpect(jsonPath("$.itens", hasSize(0)));
    }

    @Test
    void perfilMostraDadosExtraidosEAvaliacoes() throws Exception {
        Candidato c = processado("Fabio Cruz", "java", "sql");
        String vagaId = VagaTest.criarVaga(mvc, token, VagaTest.VAGA_JSON);
        llm.responder(AvaliadorTest.resposta(77, "bom perfil"));
        mvc.perform(get("/api/vagas/" + vagaId + "/ranking").header("Authorization", auth()));

        mvc.perform(get("/api/candidatos/" + c.getId()).header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Fabio Cruz"))
                .andExpect(jsonPath("$.competencias", hasSize(2)))
                .andExpect(jsonPath("$.experiencias[0].cargo").value("Programador"))
                .andExpect(jsonPath("$.idiomas[0].nivel").value("B2"))
                .andExpect(jsonPath("$.avaliacoes[0].vagaId").value(vagaId))
                .andExpect(jsonPath("$.avaliacoes[0].nota").value(77))
                .andExpect(jsonPath("$.ultimoCurriculo.estado").value("PROCESSADO"));
    }

    @Test
    void perfilComErroMostraMensagem() throws Exception {
        Candidato c = rececao.receber(empresaId, "Gil", "gil@exemplo.pt", TestPdfs.soImagem(),
                OrigemCurriculo.UPLOAD, null, null);
        processador.processarPendentes();

        mvc.perform(get("/api/candidatos/" + c.getId()).header("Authorization", auth()))
                .andExpect(jsonPath("$.ultimoCurriculo.estado").value("ERRO"))
                .andExpect(jsonPath("$.ultimoCurriculo.erroMensagem").value("PDF sem texto (possivelmente digitalizado)"));
    }

    @Test
    void pdfDescarregaComTipoCerto() throws Exception {
        Candidato c = processado("Hugo Reis", "java");

        byte[] pdf = mvc.perform(get("/api/candidatos/" + c.getId() + "/curriculo.pdf").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("inline")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    void painelContaSoDaEmpresa() throws Exception {
        VagaTest.criarVaga(mvc, token, VagaTest.VAGA_JSON);
        processado("Ines Mar", "java");
        rececao.receber(empresaId, "Joao", "joao@exemplo.pt", TestPdfs.soImagem(), OrigemCurriculo.UPLOAD, null, null);
        processador.processarPendentes();
        String outra = TestAuth.registar(mvc, "Outra");
        VagaTest.criarVaga(mvc, outra, VagaTest.VAGA_JSON);
        VagaTest.criarVaga(mvc, outra, VagaTest.VAGA_JSON);

        mvc.perform(get("/api/painel").header("Authorization", auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vagasAbertas").value(1))
                .andExpect(jsonPath("$.candidatos").value(2))
                .andExpect(jsonPath("$.curriculosPendentes").value(0))
                .andExpect(jsonPath("$.curriculosComErro").value(1));
    }

    @Test
    void outraEmpresaDa404EmTodos() throws Exception {
        Candidato c = processado("Lara Paz", "java");
        String outra = TestAuth.registar(mvc, "Intrusa");
        String vagaDaOutra = VagaTest.criarVaga(mvc, outra, VagaTest.VAGA_JSON);

        mvc.perform(get("/api/candidatos/" + c.getId()).header("Authorization", TestAuth.bearer(outra)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/candidatos/" + c.getId() + "/curriculo.pdf").header("Authorization", TestAuth.bearer(outra)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/vagas/" + vagaDaOutra + "/candidatos/" + c.getId() + "/decisao")
                        .header("Authorization", TestAuth.bearer(outra))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"REJEITADO\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/candidatos").header("Authorization", TestAuth.bearer(outra)))
                .andExpect(jsonPath("$.itens", hasSize(0)));
    }
}
