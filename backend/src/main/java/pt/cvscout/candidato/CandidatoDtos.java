package pt.cvscout.candidato;

import java.util.UUID;

public final class CandidatoDtos {

    private CandidatoDtos() {
    }

    public record UploadResposta(UUID candidatoId) {
    }
}
