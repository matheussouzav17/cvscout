package pt.cvscout.comum;

import org.springframework.http.HttpStatus;

/** 404. Usado também quando o recurso existe mas pertence a outra empresa, para não revelar que existe. */
public class NaoEncontradoException extends ApiException {

    public NaoEncontradoException(String codigo) {
        super(HttpStatus.NOT_FOUND, codigo, "Recurso não encontrado.");
    }
}
