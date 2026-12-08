package pt.cvscout.publico;

import pt.cvscout.vaga.TipoRequisito;

import java.util.List;

public final class PublicoDtos {

    private PublicoDtos() {
    }

    public record RequisitoPublico(String texto, TipoRequisito tipo) {
    }

    public record VagaPublica(String titulo, String descricao, String nomeEmpresa, List<RequisitoPublico> requisitos,
                              String avisoIa, String textoConsentimento) {
    }

    public record Mensagem(String mensagem) {
    }
}
