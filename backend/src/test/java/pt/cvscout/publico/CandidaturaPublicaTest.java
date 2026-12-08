package pt.cvscout.publico;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import pt.cvscout.IntegrationTest;
import pt.cvscout.TestAuth;
import pt.cvscout.cv.TestPdfs;
import pt.cvscout.vaga.VagaTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CandidaturaPublicaTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    String tokenAdmin;
    String vagaId;
    String tokenPublico;
    String email;

    @BeforeEach
    void vaga() throws Exception {
        tokenAdmin = TestAuth.registar(mvc, "Empresa Pública");
        vagaId = VagaTest.criarVaga(mvc, tokenAdmin, VagaTest.VAGA_JSON);
        String vaga = mvc.perform(get("/api/vagas/" + vagaId).header("Authorization", TestAuth.bearer(tokenAdmin)))
                .andReturn().getResponse().getContentAsString();
        String link = JsonPath.read(vaga, "$.linkPublico");
        tokenPublico = link.substring(link.lastIndexOf('/') + 1);
        email = "cand-" + UUID.randomUUID() + "@exemplo.pt";
    }

    private int curriculosDaVaga() {
        return jdbc.queryForObject("SELECT count(*) FROM curriculo WHERE vaga_id = ?::uuid", Integer.class, vagaId);
    }

    private MockMultipartFile pdf(byte[] bytes) {
        return new MockMultipartFile("ficheiro", "cv.pdf", MediaType.APPLICATION_PDF_VALUE, bytes);
    }

    @Test
    void paginaPublicaMostraVagaAvisoIaEConsentimento() throws Exception {
        mvc.perform(get("/api/publico/vagas/" + tokenPublico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Programador Júnior Java"))
                .andExpect(jsonPath("$.nomeEmpresa").value("Empresa Pública"))
                .andExpect(jsonPath("$.requisitos.length()").value(2))
                .andExpect(jsonPath("$.avisoIa").value(
                        "Este processo usa inteligência artificial para apoiar o recrutador. "
                                + "A decisão final é sempre tomada por uma pessoa."))
                .andExpect(jsonPath("$.textoConsentimento").isNotEmpty());
    }

    @Test
    void candidaturaValidaFicaPendente() throws Exception {
        mvc.perform(multipart("/api/publico/vagas/" + tokenPublico + "/candidaturas")
                        .file(pdf(TestPdfs.cvNormal()))
                        .param("nome", "Ana Sousa").param("email", email).param("consentimento", "true"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.mensagem").value("Recebemos a sua candidatura."));

        assertThat(curriculosDaVaga()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT origem || '/' || estado FROM curriculo WHERE vaga_id = ?::uuid",
                String.class, vagaId)).isEqualTo("LINK/PENDENTE");
        assertThat(jdbc.queryForObject("SELECT consentimento_em IS NOT NULL FROM candidato WHERE email = ?",
                Boolean.class, email)).isTrue();
        assertThat(emails.enviados()).hasSize(1);
        assertThat(emails.enviados().get(0).para()).isEqualTo(email);
        assertThat(emails.enviados().get(0).corpo()).contains("/remocao/");
    }

    @Test
    void semConsentimentoDa400ENaoGrava() throws Exception {
        mvc.perform(multipart("/api/publico/vagas/" + tokenPublico + "/candidaturas")
                        .file(pdf(TestPdfs.cvNormal()))
                        .param("nome", "Ana").param("email", email))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("consentimento_obrigatorio"));

        assertThat(curriculosDaVaga()).isZero();
        assertThat(emails.enviados()).isEmpty();
    }

    @Test
    void ficheiroInvalidoDa400() throws Exception {
        mvc.perform(multipart("/api/publico/vagas/" + tokenPublico + "/candidaturas")
                        .file(pdf(TestPdfs.falso()))
                        .param("nome", "Ana").param("email", email).param("consentimento", "true"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("ficheiro_invalido"));

        assertThat(curriculosDaVaga()).isZero();
    }

    @Test
    void emailInvalidoDa400() throws Exception {
        mvc.perform(multipart("/api/publico/vagas/" + tokenPublico + "/candidaturas")
                        .file(pdf(TestPdfs.cvNormal()))
                        .param("nome", "Ana").param("email", "nao-e-email").param("consentimento", "true"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("dados_invalidos"));
    }

    @Test
    void vagaFechadaDa404ENaoGrava() throws Exception {
        mvc.perform(post("/api/vagas/" + vagaId + "/fechar").header("Authorization", TestAuth.bearer(tokenAdmin)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/publico/vagas/" + tokenPublico))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("vaga_indisponivel"));
        mvc.perform(multipart("/api/publico/vagas/" + tokenPublico + "/candidaturas")
                        .file(pdf(TestPdfs.cvNormal()))
                        .param("nome", "Ana").param("email", email).param("consentimento", "true"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("vaga_indisponivel"));

        assertThat(curriculosDaVaga()).isZero();
    }

    @Test
    void tokenInventadoDa404() throws Exception {
        mvc.perform(get("/api/publico/vagas/inventado1234567890abc"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("vaga_indisponivel"));
    }
}
