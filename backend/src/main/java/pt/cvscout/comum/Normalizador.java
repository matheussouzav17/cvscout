package pt.cvscout.comum;

import java.text.Normalizer;
import java.util.Locale;

/** Forma canónica de competências e requisitos, para comparar "Inglês" com "ingles" ou "Node.js" com "nodejs". */
public final class Normalizador {

    private Normalizador() {
    }

    /** Minúsculas, sem acentos, sem pontos, espaços colapsados e sem espaços nas pontas. */
    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcentos.toLowerCase(Locale.ROOT)
                .replace(".", "")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
