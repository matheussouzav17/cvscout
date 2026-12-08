package pt.cvscout.cv;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import pt.cvscout.ia.LlmClient;
import pt.cvscout.ia.LlmIndisponivelException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Transforma o texto de um CV em {@link CvDados} através da LLM, validando a resposta. */
@Service
public class CvExtractor {

    static final int TENTATIVAS = 2;
    static final int MAX_CARACTERES = 30_000;
    private static final Set<String> NIVEIS = Set.of("A1", "A2", "B1", "B2", "C1", "C2", "NATIVO");
    private static final Pattern BLOCO_MARKDOWN = Pattern.compile("```(?:json)?\\s*(.*?)\\s*```", Pattern.DOTALL);

    private final LlmClient llm;
    private final JsonMapper json;
    private final String instrucoes;

    public CvExtractor(LlmClient llm, JsonMapper json) {
        this.llm = llm;
        this.json = json;
        this.instrucoes = lerPrompt("prompts/extracao-cv.txt");
    }

    /**
     * Pede à LLM os dados do CV. Uma resposta inválida (ou a LLM indisponível) conta como tentativa;
     * à segunda falha lança {@link ExtracaoInvalidaException}.
     */
    public CvDados extrair(String textoCv) {
        String conteudo = textoCv.length() > MAX_CARACTERES ? textoCv.substring(0, MAX_CARACTERES) : textoCv;
        RuntimeException ultima = null;
        for (int i = 0; i < TENTATIVAS; i++) {
            try {
                return validar(json.readValue(semMarkdown(llm.completarJson(instrucoes, conteudo)), CvBruto.class));
            } catch (LlmIndisponivelException | RespostaInvalida | tools.jackson.core.JacksonException e) {
                ultima = e;
            }
        }
        throw new ExtracaoInvalidaException("Não foi possível ler o currículo automaticamente", ultima);
    }

    static String semMarkdown(String resposta) {
        Matcher m = BLOCO_MARKDOWN.matcher(resposta);
        return m.find() ? m.group(1) : resposta.strip();
    }

    private static CvDados validar(CvBruto b) {
        if (b == null || b.competencias() == null || b.experiencias() == null
                || b.formacoes() == null || b.idiomas() == null) {
            throw new RespostaInvalida("listas em falta");
        }
        List<CvDados.Experiencia> experiencias = b.experiencias().stream()
                .map(e -> new CvDados.Experiencia(texto(e.empresa()), texto(e.cargo()),
                        mes(e.inicio(), false), mes(e.fim(), true), e.descricao()))
                .toList();
        List<CvDados.Formacao> formacoes = b.formacoes().stream()
                .map(f -> new CvDados.Formacao(texto(f.instituicao()), texto(f.curso()), f.grau(), f.anoFim()))
                .toList();
        List<String> competencias = b.competencias().stream()
                .filter(Objects::nonNull).map(String::strip).filter(s -> !s.isEmpty()).toList();
        List<CvDados.Idioma> idiomas = b.idiomas().stream()
                .map(i -> {
                    String nivel = i.nivel() == null ? null : i.nivel().strip().toUpperCase();
                    if (!NIVEIS.contains(nivel)) {
                        throw new RespostaInvalida("nível de idioma inválido: " + i.nivel());
                    }
                    return new CvDados.Idioma(texto(i.nome()), nivel);
                })
                .toList();
        return new CvDados(b.nome(), b.email(), b.telefone(), experiencias, formacoes, competencias, idiomas);
    }

    private static String texto(String s) {
        if (s == null || s.isBlank()) {
            throw new RespostaInvalida("campo obrigatório vazio");
        }
        return s.strip();
    }

    private static YearMonth mes(String s, boolean podeSerNulo) {
        if (s == null) {
            if (podeSerNulo) {
                return null;
            }
            throw new RespostaInvalida("data em falta");
        }
        try {
            return YearMonth.parse(s.strip());
        } catch (DateTimeParseException e) {
            throw new RespostaInvalida("data inválida: " + s);
        }
    }

    private static String lerPrompt(String caminho) {
        try {
            return new ClassPathResource(caminho).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Resposta da LLM com JSON bem formado mas que não respeita o formato pedido. */
    private static final class RespostaInvalida extends RuntimeException {
        RespostaInvalida(String mensagem) {
            super(mensagem);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CvBruto(String nome, String email, String telefone, List<ExpBruta> experiencias,
                   List<FormBruta> formacoes, List<String> competencias, List<IdiomaBruto> idiomas) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ExpBruta(String empresa, String cargo, String inicio, String fim, String descricao) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record FormBruta(String instituicao, String curso, String grau, Integer anoFim) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record IdiomaBruto(String nome, String nivel) {
    }
}
