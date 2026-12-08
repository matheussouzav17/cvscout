package pt.cvscout.candidato;

import jakarta.validation.constraints.NotNull;
import pt.cvscout.ranking.EstadoAvaliacao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CandidatoDtos {

    private CandidatoDtos() {
    }

    public record UploadResposta(UUID candidatoId) {
    }

    public record DecisaoPedido(@NotNull EstadoDecisao estado) {
    }

    public record DecisaoResposta(UUID vagaId, UUID candidatoId, EstadoDecisao estado, Instant atualizadaEm) {
    }

    public record ItemPesquisa(UUID id, String nome, String email, List<String> competencias, int anosExperiencia,
                               EstadoCurriculo ultimoCurriculoEstado) {
    }

    public record Pagina(List<ItemPesquisa> itens, int pagina, int totalPaginas, int total) {
    }

    public record ExperienciaDto(String empresa, String cargo, String inicio, String fim, String descricao) {
    }

    public record FormacaoDto(String instituicao, String curso, String grau, Integer anoFim) {
    }

    public record IdiomaDto(String nome, String nivel) {
    }

    public record AvaliacaoDto(UUID vagaId, String vagaTitulo, Integer nota, String justificacao,
                               EstadoAvaliacao estado, Instant criadaEm) {
    }

    public record UltimoCurriculo(EstadoCurriculo estado, String erroMensagem, OrigemCurriculo origem,
                                  Instant criadoEm) {
    }

    public record Perfil(UUID id, String nome, String email, String telefone, Instant criadoEm, Instant expiraEm,
                         int anosExperiencia, List<ExperienciaDto> experiencias, List<FormacaoDto> formacoes,
                         List<String> competencias, List<IdiomaDto> idiomas, List<AvaliacaoDto> avaliacoes,
                         List<DecisaoResposta> decisoes, UltimoCurriculo ultimoCurriculo) {
    }

    public record Painel(long vagasAbertas, long candidatos, long curriculosPendentes, long curriculosComErro) {
    }
}
