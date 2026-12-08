package pt.cvscout.cv;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.cvscout.ia.FakeLlmClient;
import tools.jackson.databind.json.JsonMapper;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CvExtractorTest {

    static final String JSON_VALIDO = """
            {"nome":"Ana Sousa","email":"ana.sousa@exemplo.pt","telefone":"912345678",
             "experiencias":[
               {"empresa":"Empresa Ficticia","cargo":"Programadora Java","inicio":"2023-03","fim":null,"descricao":"APIs REST"},
               {"empresa":"Startup X","cargo":"Estagiaria","inicio":"2022-02","fim":"2022-08","descricao":null}],
             "formacoes":[{"instituicao":"Universidade Y","curso":"Engenharia Informatica","grau":"Licenciatura","anoFim":2022}],
             "competencias":["Java","Spring Boot","SQL"],
             "idiomas":[{"nome":"Inglês","nivel":"C1"},{"nome":"Português","nivel":"NATIVO"}]}
            """;

    private FakeLlmClient llm;
    private CvExtractor extractor;

    @BeforeEach
    void setUp() {
        llm = new FakeLlmClient();
        extractor = new CvExtractor(llm, JsonMapper.builder().build());
    }

    @Test
    void jsonValidoViraCvDados() {
        llm.responder(JSON_VALIDO);

        CvDados dados = extractor.extrair("texto do cv");

        assertThat(dados.nome()).isEqualTo("Ana Sousa");
        assertThat(dados.experiencias()).hasSize(2);
        assertThat(dados.experiencias().get(0).inicio()).isEqualTo(YearMonth.of(2023, 3));
        assertThat(dados.experiencias().get(0).fim()).isNull();
        assertThat(dados.competencias()).containsExactly("Java", "Spring Boot", "SQL");
        assertThat(dados.idiomas()).extracting(CvDados.Idioma::nivel).containsExactly("C1", "NATIVO");
        assertThat(llm.chamadas().get(0).conteudo()).isEqualTo("texto do cv");
    }

    @Test
    void respostaDentroDeBlocoMarkdownTambemServe() {
        llm.responder("```json\n" + JSON_VALIDO + "\n```");

        assertThat(extractor.extrair("cv").nome()).isEqualTo("Ana Sousa");
    }

    @Test
    void jsonInvalidoRepeteUmaVez() {
        llm.responder("lixo").responder(JSON_VALIDO);

        assertThat(extractor.extrair("cv").nome()).isEqualTo("Ana Sousa");
        assertThat(llm.chamadas()).hasSize(2);
    }

    @Test
    void duasFalhasLancamExcecao() {
        llm.responder("lixo").responder("{}");

        assertThatThrownBy(() -> extractor.extrair("cv")).isInstanceOf(ExtracaoInvalidaException.class);
        assertThat(llm.chamadas()).hasSize(2);
    }

    @Test
    void llmIndisponivelContaComoTentativa() {
        llm.falhar().responder(JSON_VALIDO);

        assertThat(extractor.extrair("cv").nome()).isEqualTo("Ana Sousa");
    }

    @Test
    void dataMalFormadaEInvalida() {
        String mau = JSON_VALIDO.replace("\"2023-03\"", "\"marco 2023\"");
        llm.responder(mau).responder(mau);

        assertThatThrownBy(() -> extractor.extrair("cv")).isInstanceOf(ExtracaoInvalidaException.class);
    }

    @Test
    void nivelDeIdiomaForaDoConjuntoEInvalido() {
        String mau = JSON_VALIDO.replace("\"C1\"", "\"Fluente\"");
        llm.responder(mau).responder(mau);

        assertThatThrownBy(() -> extractor.extrair("cv")).isInstanceOf(ExtracaoInvalidaException.class);
    }

    @Test
    void promptPedeParaNaoIncluirDadosSensiveis() {
        llm.responder(JSON_VALIDO);
        extractor.extrair("cv");

        String instrucoes = llm.chamadas().get(0).instrucoes().toLowerCase();
        assertThat(instrucoes).contains("idade", "data de nascimento", "género", "estado civil",
                "nacionalidade", "morada", "foto");
    }
}
