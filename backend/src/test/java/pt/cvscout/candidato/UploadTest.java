package pt.cvscout.candidato;

import com.jayway.jsonpath.JsonPath;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UploadTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    private MockMultipartFile pdf() {
        return new MockMultipartFile("ficheiro", "cv.pdf", MediaType.APPLICATION_PDF_VALUE, TestPdfs.cvNormal());
    }

    @Test
    void recrutadorFazUpload() throws Exception {
        String token = TestAuth.registar(mvc, "Empresa Upload");
        String vagaId = VagaTest.criarVaga(mvc, token, VagaTest.VAGA_JSON);

        String resposta = mvc.perform(multipart("/api/candidatos/upload").file(pdf())
                        .header("Authorization", TestAuth.bearer(token))
                        .param("nome", "Bruno Lima").param("email", "bruno-" + UUID.randomUUID() + "@exemplo.pt")
                        .param("vagaId", vagaId))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String candidatoId = JsonPath.read(resposta, "$.candidatoId");

        assertThat(jdbc.queryForObject("SELECT origem FROM curriculo WHERE candidato_id = ?::uuid",
                String.class, candidatoId)).isEqualTo("UPLOAD");
        assertThat(jdbc.queryForObject("SELECT consentimento_em IS NULL FROM candidato WHERE id = ?::uuid",
                Boolean.class, candidatoId)).isTrue();
        assertThat(emails.enviados()).isEmpty();
    }

    @Test
    void uploadSemVagaTambemFunciona() throws Exception {
        String token = TestAuth.registar(mvc, "Empresa Upload 2");

        mvc.perform(multipart("/api/candidatos/upload").file(pdf())
                        .header("Authorization", TestAuth.bearer(token))
                        .param("nome", "Carla").param("email", "carla-" + UUID.randomUUID() + "@exemplo.pt"))
                .andExpect(status().isAccepted());
    }

    @Test
    void vagaDeOutraEmpresaDa404() throws Exception {
        String tokenA = TestAuth.registar(mvc, "Empresa A");
        String tokenB = TestAuth.registar(mvc, "Empresa B");
        String vagaDeA = VagaTest.criarVaga(mvc, tokenA, VagaTest.VAGA_JSON);

        mvc.perform(multipart("/api/candidatos/upload").file(pdf())
                        .header("Authorization", TestAuth.bearer(tokenB))
                        .param("nome", "Dina").param("email", "dina-" + UUID.randomUUID() + "@exemplo.pt")
                        .param("vagaId", vagaDeA))
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM curriculo WHERE vaga_id = ?::uuid",
                Integer.class, vagaDeA)).isZero();
    }

    @Test
    void semTokenDa401() throws Exception {
        mvc.perform(multipart("/api/candidatos/upload").file(pdf())
                        .param("nome", "X").param("email", "x@exemplo.pt"))
                .andExpect(status().isUnauthorized());
    }
}
