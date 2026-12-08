package pt.cvscout.ranking;

public class AvaliacaoInvalidaException extends RuntimeException {

    public AvaliacaoInvalidaException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
