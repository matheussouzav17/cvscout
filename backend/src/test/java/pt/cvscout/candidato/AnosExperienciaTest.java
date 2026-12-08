package pt.cvscout.candidato;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnosExperienciaTest {

    static final YearMonth DEZ_2026 = YearMonth.of(2026, 12);

    @Test
    void empregoAtualContaAteAoMesAtual() {
        var periodos = List.of(new CandidatoService.Periodo(LocalDate.of(2024, 1, 1), null));

        assertThat(CandidatoService.anosExperiencia(periodos, DEZ_2026)).isEqualTo(2);
    }

    @Test
    void somaPeriodosEArredondaParaBaixo() {
        var periodos = List.of(
                new CandidatoService.Periodo(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 12, 1)),
                new CandidatoService.Periodo(LocalDate.of(2022, 1, 1), LocalDate.of(2022, 11, 1)));

        assertThat(CandidatoService.anosExperiencia(periodos, DEZ_2026)).isEqualTo(1);
    }

    @Test
    void semExperienciaEZero() {
        assertThat(CandidatoService.anosExperiencia(List.of(), DEZ_2026)).isZero();
    }
}
