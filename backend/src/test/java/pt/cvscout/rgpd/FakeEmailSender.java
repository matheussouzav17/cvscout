package pt.cvscout.rgpd;

import java.util.ArrayList;
import java.util.List;

/** Regista os e-mails "enviados" para os testes poderem verificá-los. */
public class FakeEmailSender implements EmailSender {

    public record Email(String para, String assunto, String corpo) {
    }

    private final List<Email> enviados = new ArrayList<>();

    @Override
    public synchronized void enviar(String para, String assunto, String corpo) {
        enviados.add(new Email(para, assunto, corpo));
    }

    public synchronized List<Email> enviados() {
        return List.copyOf(enviados);
    }

    public synchronized void limpar() {
        enviados.clear();
    }
}
