package pt.cvscout.ia;

public class LlmIndisponivelException extends RuntimeException {

    public LlmIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
