package pt.cvscout.ranking;

import java.util.List;

/**
 * O que a LLM vê de um candidato na avaliação: competências e percurso, sem dados pessoais
 * (nome, e-mail, telefone, idade, género, estado civil, nacionalidade, morada, foto).
 */
public record PerfilAnonimo(
        List<ExperienciaAnonima> experiencias,
        List<FormacaoAnonima> formacoes,
        List<String> competencias,
        List<IdiomaNivel> idiomas) {

    /** Datas em YYYY-MM; {@code fim} nulo = emprego atual. */
    public record ExperienciaAnonima(String cargo, String empresa, String inicio, String fim, String descricao) {
    }

    public record FormacaoAnonima(String curso, String grau, Integer anoFim) {
    }

    public record IdiomaNivel(String nome, String nivel) {
    }
}
