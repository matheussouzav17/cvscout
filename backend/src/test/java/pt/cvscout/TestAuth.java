package pt.cvscout;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ajudas de autenticação para os testes de integração. */
public final class TestAuth {

    private TestAuth() {
    }

    /** Regista uma empresa nova com um admin de e-mail aleatório e devolve o token JWT. */
    public static String registar(MockMvc mvc, String nomeEmpresa) throws Exception {
        String email = "admin-" + UUID.randomUUID() + "@exemplo.pt";
        String body = """
                {"nomeEmpresa":"%s","nome":"Admin","email":"%s","password":"segredo123"}
                """.formatted(nomeEmpresa, email);
        String resposta = mvc.perform(post("/api/auth/registo")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.token");
    }

    /** Faz login e devolve o token JWT. */
    public static String login(MockMvc mvc, String email, String password) throws Exception {
        String resposta = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.token");
    }

    /** Valor do cabeçalho Authorization. */
    public static String bearer(String token) {
        return "Bearer " + token;
    }

    /** Lê uma claim do payload do JWT (sem validar a assinatura). */
    public static String claim(String token, String nome) {
        String payload = new String(java.util.Base64.getUrlDecoder().decode(token.split("[.]")[1]));
        return JsonPath.read(payload, "$." + nome);
    }
}
