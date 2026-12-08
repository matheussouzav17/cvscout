package pt.cvscout.vaga;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.cvscout.IntegrationTest;
import pt.cvscout.TestAuth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class VagaTest extends IntegrationTest {

    public static final String VAGA_JSON = """
            {"titulo":"Programador Júnior Java","descricao":"Equipa de pagamentos",
             "requisitos":[{"texto":"Java","tipo":"OBRIGATORIO","peso":3},
                           {"texto":"Inglês","tipo":"DESEJAVEL","peso":1}]}
            """;

    /** Cria uma vaga e devolve o id. Reutilizado por outros testes. */
    public static String criarVaga(org.springframework.test.web.servlet.MockMvc mvc, String token, String json)
            throws Exception {
        String resposta = mvc.perform(post("/api/vagas").header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.id");
    }

    @Test
    void criaEListaVaga() throws Exception {
        String token = TestAuth.registar(mvc, "Empresa Vagas");

        String resposta = mvc.perform(post("/api/vagas").header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(VAGA_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ABERTA"))
                .andExpect(jsonPath("$.requisitos", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        String link = JsonPath.read(resposta, "$.linkPublico");
        assertThat(link).matches(".*/vagas/[A-Za-z0-9_-]{22}");

        mvc.perform(get("/api/vagas").header("Authorization", TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].linkPublico", endsWith(link.substring(link.lastIndexOf('/')))));
    }

    @Test
    void atualizarSubstituiRequisitosEFecharMudaEstado() throws Exception {
        String token = TestAuth.registar(mvc, "Empresa Edita");
        String id = criarVaga(mvc, token, VAGA_JSON);

        mvc.perform(put("/api/vagas/" + id).header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Programador Java","descricao":"x",
                                 "requisitos":[{"texto":"SQL","tipo":"OBRIGATORIO"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requisitos", hasSize(1)))
                .andExpect(jsonPath("$.requisitos[0].peso").value(1));

        mvc.perform(post("/api/vagas/" + id + "/fechar").header("Authorization", TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FECHADA"));
    }

    @Test
    void outraEmpresaRecebe404() throws Exception {
        String tokenA = TestAuth.registar(mvc, "Empresa A");
        String tokenB = TestAuth.registar(mvc, "Empresa B");
        String id = criarVaga(mvc, tokenA, VAGA_JSON);

        mvc.perform(get("/api/vagas/" + id).header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("vaga_nao_encontrada"));
        mvc.perform(put("/api/vagas/" + id).header("Authorization", TestAuth.bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON).content(VAGA_JSON))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/vagas/" + id + "/fechar").header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/vagas").header("Authorization", TestAuth.bearer(tokenB)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void tituloVazioDa400() throws Exception {
        String token = TestAuth.registar(mvc, "Empresa V");
        mvc.perform(post("/api/vagas").header("Authorization", TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\" \",\"descricao\":\"x\",\"requisitos\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("dados_invalidos"));
    }
}
