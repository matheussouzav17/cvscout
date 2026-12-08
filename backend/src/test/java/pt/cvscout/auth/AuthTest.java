package pt.cvscout.auth;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.cvscout.IntegrationTest;
import pt.cvscout.TestAuth;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthTest extends IntegrationTest {

    private String registoJson(String email) {
        return """
                {"nomeEmpresa":"Empresa X","nome":"Ana","email":"%s","password":"segredo123"}
                """.formatted(email);
    }

    @Test
    void registoDevolveTokenComEmpresaId() throws Exception {
        String token = TestAuth.registar(mvc, "Empresa A");

        assertThat(TestAuth.claim(token, "empresaId")).isNotBlank();
        assertThat(TestAuth.claim(token, "papel")).isEqualTo("ADMIN");
    }

    @Test
    void loginComPasswordErradaDa401() throws Exception {
        String email = "ana-" + UUID.randomUUID() + "@exemplo.pt";
        mvc.perform(post("/api/auth/registo").contentType(MediaType.APPLICATION_JSON).content(registoJson(email)))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"errada123\"}".formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("credenciais_invalidas"));
    }

    @Test
    void emailRepetidoDa409() throws Exception {
        String email = "rep-" + UUID.randomUUID() + "@exemplo.pt";
        mvc.perform(post("/api/auth/registo").contentType(MediaType.APPLICATION_JSON).content(registoJson(email)))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/auth/registo").contentType(MediaType.APPLICATION_JSON).content(registoJson(email)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("email_em_uso"));
    }

    @Test
    void passwordCurtaDa400() throws Exception {
        mvc.perform(post("/api/auth/registo").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nomeEmpresa":"X","nome":"Ana","email":"curta@exemplo.pt","password":"123"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rotaProtegidaSemTokenDa401() throws Exception {
        mvc.perform(get("/api/vagas")).andExpect(status().isUnauthorized());
    }

    @Test
    void recrutadorNaoPodeCriarUtilizadores() throws Exception {
        String admin = TestAuth.registar(mvc, "Empresa R");
        String emailRecrutador = "rec-" + UUID.randomUUID() + "@exemplo.pt";

        mvc.perform(post("/api/utilizadores").header("Authorization", TestAuth.bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Rui","email":"%s","password":"segredo123","papel":"RECRUTADOR"}
                                """.formatted(emailRecrutador)))
                .andExpect(status().isCreated());

        String recrutador = TestAuth.login(mvc, emailRecrutador, "segredo123");
        assertThat(TestAuth.claim(recrutador, "papel")).isEqualTo("RECRUTADOR");
        assertThat(TestAuth.claim(recrutador, "empresaId")).isEqualTo(TestAuth.claim(admin, "empresaId"));

        mvc.perform(post("/api/utilizadores").header("Authorization", TestAuth.bearer(recrutador))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Eva","email":"eva@exemplo.pt","password":"segredo123","papel":"RECRUTADOR"}
                                """))
                .andExpect(status().isForbidden());
    }
}
