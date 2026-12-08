package pt.cvscout.ranking;

import java.util.List;

public record ResultadoAvaliacao(int nota, String justificacao, List<String> cumpridos, List<String> emFalta) {
}
