package pt.cvscout.candidato;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "decisao")
public class Decisao {

    @Id
    private UUID id;

    @Column(name = "empresa_id", nullable = false)
    private UUID empresaId;

    @Column(name = "vaga_id", nullable = false)
    private UUID vagaId;

    @Column(name = "candidato_id", nullable = false)
    private UUID candidatoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoDecisao estado;

    @Column(name = "utilizador_id")
    private UUID utilizadorId;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    protected Decisao() {
    }

    public Decisao(UUID empresaId, UUID vagaId, UUID candidatoId) {
        this.id = UUID.randomUUID();
        this.empresaId = empresaId;
        this.vagaId = vagaId;
        this.candidatoId = candidatoId;
    }

    public void decidir(EstadoDecisao estado, UUID utilizadorId, Instant quando) {
        this.estado = estado;
        this.utilizadorId = utilizadorId;
        this.atualizadaEm = quando;
    }

    public UUID getVagaId() { return vagaId; }
    public UUID getCandidatoId() { return candidatoId; }
    public EstadoDecisao getEstado() { return estado; }
    public UUID getUtilizadorId() { return utilizadorId; }
    public Instant getAtualizadaEm() { return atualizadaEm; }
}
