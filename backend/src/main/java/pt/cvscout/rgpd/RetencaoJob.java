package pt.cvscout.rgpd;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;

/** RGPD: apaga diariamente os candidatos cujo prazo de retenção terminou (tudo o resto vai em cascata). */
@Component
public class RetencaoJob {

    private static final Logger log = LoggerFactory.getLogger(RetencaoJob.class);

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public RetencaoJob(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 3 * * *")
    public void agendado() {
        int apagados = apagarExpirados(clock.instant());
        log.info("Retenção RGPD: {} candidato(s) apagado(s)", apagados);
    }

    /** Apaga candidatos com {@code expira_em < agora}; devolve quantos. */
    @Transactional
    public int apagarExpirados(Instant agora) {
        return jdbc.update("DELETE FROM candidato WHERE expira_em < ?", Timestamp.from(agora));
    }
}
