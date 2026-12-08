package pt.cvscout.ia;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FakeLlmClientTest {

    @Test
    void devolveRespostasPorOrdemERegistaChamadas() {
        FakeLlmClient fake = new FakeLlmClient();
        fake.responder("{\"a\":1}");
        fake.responder("{\"b\":2}");

        assertThat(fake.completarJson("instr", "primeiro")).isEqualTo("{\"a\":1}");
        assertThat(fake.completarJson("instr", "segundo")).isEqualTo("{\"b\":2}");
        assertThat(fake.chamadas()).extracting(FakeLlmClient.Chamada::conteudo)
                .containsExactly("primeiro", "segundo");
    }

    @Test
    void falharLancaLlmIndisponivel() {
        FakeLlmClient fake = new FakeLlmClient();
        fake.falhar();

        assertThatThrownBy(() -> fake.completarJson("i", "c")).isInstanceOf(LlmIndisponivelException.class);
        assertThat(fake.chamadas()).hasSize(1);
    }

    @Test
    void semRespostaProgramadaFalhaDeFormaClara() {
        FakeLlmClient fake = new FakeLlmClient();

        assertThatThrownBy(() -> fake.completarJson("i", "c"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sem resposta programada");
    }

    @Test
    void limparApagaFilaEChamadas() {
        FakeLlmClient fake = new FakeLlmClient();
        fake.responder("x");
        fake.completarJson("i", "c");
        fake.responder("y");

        fake.limpar();

        assertThat(fake.chamadas()).isEmpty();
        assertThatThrownBy(() -> fake.completarJson("i", "c")).isInstanceOf(IllegalStateException.class);
    }
}
