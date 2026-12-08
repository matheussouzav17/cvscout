package pt.cvscout.ia;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import pt.cvscout.rgpd.FakeEmailSender;

/** Substitutos dos serviços externos (LLM e e-mail) partilhados por todos os testes de integração. */
@TestConfiguration(proxyBeanMethods = false)
public class TestLlmConfig {

    @Bean
    @Primary
    FakeLlmClient fakeLlmClient() {
        return new FakeLlmClient();
    }

    @Bean
    @Primary
    FakeEmailSender fakeEmailSender() {
        return new FakeEmailSender();
    }
}
