package pt.cvscout.ranking;

import java.util.List;
import java.util.UUID;

public final class RankingDtos {

    private RankingDtos() {
    }

    /** {@code nota} é nula quando {@code estado} = ERRO. {@code decisao}: EM_ANALISE, AVANCA ou REJEITADO. */
    public record Avaliado(UUID candidatoId, String nome, Integer nota, String justificacao, List<String> cumpridos,
                           List<String> emFalta, EstadoAvaliacao estado, String decisao) {
    }

    public record NaoCumpre(UUID candidatoId, String nome, List<String> emFalta) {
    }

    /**
     * @param pendentes candidatos ainda por avaliar: CV por processar ou acima do limite de avaliações por pedido
     * @param comErro   candidatos cujo CV mais recente não pôde ser lido
     */
    public record RankingResposta(List<Avaliado> avaliados, List<NaoCumpre> naoCumpremObrigatorios,
                                  int pendentes, int comErro, String avisoIa) {
    }
}
