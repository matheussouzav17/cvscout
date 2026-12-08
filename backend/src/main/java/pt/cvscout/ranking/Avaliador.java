package pt.cvscout.ranking;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import pt.cvscout.ia.LlmClient;
import pt.cvscout.ia.LlmIndisponivelException;
import pt.cvscout.vaga.Vaga;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pede à LLM a nota de compatibilidade de um perfil anónimo com uma vaga, validando a resposta. */
@Service
public class Avaliador {

    static final int TENTATIVAS = 2;
    static final int MAX_JUSTIFICACAO = 300;
    static final int MAX_DESCRICAO_VAGA = 5_000;
    private static final Pattern BLOCO_MARKDOWN = Pattern.compile("```(?:json)?\\s*(.*?)\\s*```", Pattern.DOTALL);

    private final LlmClient llm;
    private final JsonMapper json;
    private final String instrucoes;

    public Avaliador(LlmClient llm, JsonMapper json) {
        this.llm = llm;
        this.json = json;
        try {
            this.instrucoes = new ClassPathResource("prompts/avaliacao.txt").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Duas tentativas; à segunda resposta inválida (ou LLM indisponível) lança {@link AvaliacaoInvalidaException}. */
    public ResultadoAvaliacao avaliar(PerfilAnonimo perfil, Vaga vaga) {
        String conteudo = conteudo(perfil, vaga);
        RuntimeException ultima = null;
        for (int i = 0; i < TENTATIVAS; i++) {
            try {
                return validar(json.readValue(semMarkdown(llm.completarJson(instrucoes, conteudo)), Bruto.class));
            } catch (LlmIndisponivelException | JacksonException | IllegalArgumentException e) {
                ultima = e;
            }
        }
        throw new AvaliacaoInvalidaException("A IA não conseguiu avaliar este candidato", ultima);
    }

    private String conteudo(PerfilAnonimo perfil, Vaga vaga) {
        String descricao = vaga.getDescricao().length() > MAX_DESCRICAO_VAGA
                ? vaga.getDescricao().substring(0, MAX_DESCRICAO_VAGA) : vaga.getDescricao();
        Map<String, Object> dadosVaga = Map.of(
                "titulo", vaga.getTitulo(),
                "descricao", descricao,
                "requisitos", vaga.getRequisitos().stream()
                        .map(r -> Map.of("texto", r.getTexto(), "tipo", r.getTipo().name(), "peso", r.getPeso()))
                        .toList());
        return json.writeValueAsString(Map.of("vaga", dadosVaga, "candidato", perfil));
    }

    private static ResultadoAvaliacao validar(Bruto b) {
        if (b == null || b.nota() == null || b.nota() < 0 || b.nota() > 100) {
            throw new IllegalArgumentException("nota fora de 0..100");
        }
        if (b.justificacao() == null || b.justificacao().isBlank()) {
            throw new IllegalArgumentException("justificação vazia");
        }
        String justificacao = b.justificacao().strip();
        if (justificacao.length() > MAX_JUSTIFICACAO) {
            justificacao = justificacao.substring(0, MAX_JUSTIFICACAO);
        }
        return new ResultadoAvaliacao(b.nota(), justificacao, limpa(b.cumpridos()), limpa(b.emFalta()));
    }

    private static List<String> limpa(List<String> lista) {
        return lista == null ? List.of() : lista.stream().filter(Objects::nonNull).map(String::strip).toList();
    }

    private static String semMarkdown(String resposta) {
        if (resposta == null) {
            throw new IllegalArgumentException("resposta vazia");
        }
        Matcher m = BLOCO_MARKDOWN.matcher(resposta);
        return m.find() ? m.group(1) : resposta.strip();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Bruto(Integer nota, String justificacao, List<String> cumpridos, List<String> emFalta) {
    }
}
