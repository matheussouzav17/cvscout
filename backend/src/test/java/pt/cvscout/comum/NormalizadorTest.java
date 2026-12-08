package pt.cvscout.comum;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class NormalizadorTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "'  Inglês '|ingles",
            "Node.js|nodejs",
            "JAVA|java",
            "Spring  Boot|spring boot",
            "Ação|acao"
    })
    void normaliza(String entrada, String esperado) {
        assertThat(Normalizador.normalizar(entrada)).isEqualTo(esperado);
    }
}
