package pt.cvscout.cv;

public class ExtracaoInvalidaException extends RuntimeException {

    public ExtracaoInvalidaException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
