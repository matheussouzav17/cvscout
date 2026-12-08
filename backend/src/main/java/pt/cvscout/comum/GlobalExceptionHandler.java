package pt.cvscout.comum;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import pt.cvscout.cv.PdfInvalidoException;

import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiErro> api(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(new ApiErro(e.getCodigo(), e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErro> validacao(MethodArgumentNotValidException e) {
        String detalhe = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErro("dados_invalidos", detalhe));
    }

    /** Qualquer PDF recusado na receção responde 400 ficheiro_invalido. */
    @ExceptionHandler({PdfInvalidoException.class, MaxUploadSizeExceededException.class})
    ResponseEntity<ApiErro> ficheiro(Exception e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErro("ficheiro_invalido", "O ficheiro tem de ser um PDF até 5 MB."));
    }

    /** JSON mal formado ou valor de enum desconhecido. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErro> corpoInvalido(HttpMessageNotReadableException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiErro("dados_invalidos", "Corpo do pedido inválido."));
    }
}
