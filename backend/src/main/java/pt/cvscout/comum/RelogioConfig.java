package pt.cvscout.comum;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
public class RelogioConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Tarefas agendadas (processamento de CVs, retenção). Desligadas nos testes, que chamam os métodos diretamente. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "cvscout.agendamento.ativo", havingValue = "true", matchIfMissing = true)
    static class Agendamento {
    }
}
