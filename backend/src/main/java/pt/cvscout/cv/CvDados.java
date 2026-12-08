package pt.cvscout.cv;

import java.time.YearMonth;
import java.util.List;

/** Dados estruturados de um currículo, como devolvidos (e validados) da LLM. */
public record CvDados(
        String nome,
        String email,
        String telefone,
        List<Experiencia> experiencias,
        List<Formacao> formacoes,
        List<String> competencias,
        List<Idioma> idiomas) {

    /** {@code fim} nulo significa emprego atual. */
    public record Experiencia(String empresa, String cargo, YearMonth inicio, YearMonth fim, String descricao) {
    }

    public record Formacao(String instituicao, String curso, String grau, Integer anoFim) {
    }

    /** {@code nivel}: A1, A2, B1, B2, C1, C2 ou NATIVO. */
    public record Idioma(String nome, String nivel) {
    }
}
