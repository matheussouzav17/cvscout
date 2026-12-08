package pt.cvscout.comum;

import org.springframework.http.HttpStatus;

import java.util.regex.Pattern;

/** Validações de campos que chegam por multipart (onde o @Valid dos records não se aplica). */
public final class Validacao {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private Validacao() {
    }

    public static String texto(String valor, String campo, int max) {
        if (valor == null || valor.isBlank() || valor.length() > max) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "dados_invalidos", campo + ": obrigatório (máx. " + max + ")");
        }
        return valor.strip();
    }

    public static String email(String valor) {
        String e = texto(valor, "email", 320);
        if (!EMAIL.matcher(e).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "dados_invalidos", "email: formato inválido");
        }
        return e;
    }
}
