package pt.cvscout.comum;

import org.springframework.http.HttpStatus;

/** Erro de negócio com estado HTTP e código estável, convertido em {@link ApiErro} pelo handler global. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;

    public ApiException(HttpStatus status, String codigo, String mensagem) {
        super(mensagem);
        this.status = status;
        this.codigo = codigo;
    }

    public HttpStatus getStatus() { return status; }
    public String getCodigo() { return codigo; }
}
