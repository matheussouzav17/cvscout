package pt.cvscout;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pt.cvscout.ia.FakeLlmClient;
import pt.cvscout.ia.TestLlmConfig;
import pt.cvscout.rgpd.FakeEmailSender;

/** Base de todos os testes de integração: contexto Spring completo + Postgres em Testcontainers. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestLlmConfig.class})
public abstract class IntegrationTest {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected FakeLlmClient llm;

    @Autowired
    protected FakeEmailSender emails;

    @org.junit.jupiter.api.BeforeEach
    void limparLlmFalsa() {
        llm.limpar();
        emails.limpar();
    }
}
