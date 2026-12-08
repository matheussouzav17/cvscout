package pt.cvscout.ranking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.cvscout.ia.FakeLlmClient;
import pt.cvscout.vaga.TipoRequisito;
import pt.cvscout.vaga.Vaga;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class AvaliadorTest {

    public static String resposta(int nota, String justificacao) {
        return """
                {"nota":%d,"justificacao":"%s","cumpridos":["Java"],"emFalta":["Spring"]}
                """.formatted(nota, justificacao);
    }

    private FakeLlmClient llm;
    private Avaliador avaliador;
    private Vaga vaga;
    private PerfilAnonimo perfil;

    @BeforeEach
    void setUp() {
        llm = new FakeLlmClient();
        avaliador = new Avaliador(llm, JsonMapper.builder().build());
        vaga = new Vaga(UUID.randomUUID(), "Programador Java", "Equipa de pagamentos");
        vaga.substituirRequisitos(List.of(
                new Vaga.NovoRequisito("Java", TipoRequisito.OBRIGATORIO, 3),
                new Vaga.NovoRequisito("Spring", TipoRequisito.DESEJAVEL, 1)));
        perfil = new PerfilAnonimo(
                List.of(new PerfilAnonimo.ExperienciaAnonima("Programador", "Empresa Ficticia", "2023-01", null, "APIs")),
                List.of(new PerfilAnonimo.FormacaoAnonima("Informatica", "Licenciatura", 2022)),
                List.of("Java", "SQL"),
                List.of(new PerfilAnonimo.IdiomaNivel("Inglês", "B2")));
    }

    @Test
    void respostaValidaViraResultado() {
        llm.responder(resposta(80, "Java forte, falta Spring"));

        ResultadoAvaliacao r = avaliador.avaliar(perfil, vaga);

        assertThat(r.nota()).isEqualTo(80);
        assertThat(r.justificacao()).isEqualTo("Java forte, falta Spring");
        assertThat(r.cumpridos()).containsExactly("Java");
        assertThat(r.emFalta()).containsExactly("Spring");
    }

    @Test
    void conteudoEnviadoTemRequisitosDaVagaEPerfil() {
        llm.responder(resposta(80, "ok"));

        avaliador.avaliar(perfil, vaga);

        String conteudo = llm.chamadas().get(0).conteudo();
        assertThat(conteudo).contains("Programador Java", "OBRIGATORIO", "Spring", "SQL", "B2");
    }

    @Test
    void notaForaDoIntervaloRepete() {
        llm.responder(resposta(140, "demais")).responder(resposta(80, "ok"));

        assertThat(avaliador.avaliar(perfil, vaga).nota()).isEqualTo(80);
        assertThat(llm.chamadas()).hasSize(2);
    }

    @Test
    void duasRespostasInvalidasLancam() {
        llm.responder("lixo").responder(resposta(-1, "x"));

        assertThatThrownBy(() -> avaliador.avaliar(perfil, vaga)).isInstanceOf(AvaliacaoInvalidaException.class);
    }

    @Test
    void justificacaoVaziaEInvalida() {
        llm.responder(resposta(50, " ")).responder(resposta(50, ""));

        assertThatThrownBy(() -> avaliador.avaliar(perfil, vaga)).isInstanceOf(AvaliacaoInvalidaException.class);
    }

    @Test
    void justificacaoLongaECortadaA300() {
        llm.responder(resposta(50, "a".repeat(400)));

        assertThat(avaliador.avaliar(perfil, vaga).justificacao()).hasSize(300);
    }

    @Test
    void llmIndisponivelDuasVezesLanca() {
        llm.falhar().falhar();

        assertThatThrownBy(() -> avaliador.avaliar(perfil, vaga)).isInstanceOf(AvaliacaoInvalidaException.class);
    }
}
