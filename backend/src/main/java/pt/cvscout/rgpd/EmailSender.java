package pt.cvscout.rgpd;

/** Envio de e-mails. Na v1 a implementação só regista em log; o fornecedor real entra no plano de deploy. */
public interface EmailSender {

    void enviar(String para, String assunto, String corpo);
}
