package pt.cvscout.rgpd;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LogEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LogEmailSender.class);

    @Override
    public void enviar(String para, String assunto, String corpo) {
        log.info("E-mail (não enviado, só registo) para={} assunto=\"{}\"\n{}", para, assunto, corpo);
    }
}
