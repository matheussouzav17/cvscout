package pt.cvscout.ranking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** Avaliação de um candidato para uma vaga. Serve de cache e de registo (AI Act): que modelo, quando, com que CV. */
@Entity
@Table(name = "avaliacao")
public class Avaliacao {

    @Id
    private UUID id;

    @Column(name = "empresa_id", nullable = false)
    private UUID empresaId;

    @Column(name = "vaga_id", nullable = false)
    private UUID vagaId;

    @Column(name = "candidato_id", nullable = false)
    private UUID candidatoId;

    @Column(name = "curriculo_id", nullable = false)
    private UUID curriculoId;

    private Integer nota;

    private String justificacao;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String cumpridos;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "em_falta", nullable = false)
    private String emFalta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoAvaliacao estado;

    @Column(nullable = false)
    private String modelo;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    protected Avaliacao() {
    }

    public Avaliacao(UUID empresaId, UUID vagaId, UUID candidatoId) {
        this.id = UUID.randomUUID();
        this.empresaId = empresaId;
        this.vagaId = vagaId;
        this.candidatoId = candidatoId;
    }

    public void registar(UUID curriculoId, EstadoAvaliacao estado, Integer nota, String justificacao,
                         String cumpridosJson, String emFaltaJson, String modelo, Instant quando) {
        this.curriculoId = curriculoId;
        this.estado = estado;
        this.nota = nota;
        this.justificacao = justificacao;
        this.cumpridos = cumpridosJson;
        this.emFalta = emFaltaJson;
        this.modelo = modelo;
        this.criadaEm = quando;
    }

    public UUID getId() { return id; }
    public UUID getVagaId() { return vagaId; }
    public UUID getCandidatoId() { return candidatoId; }
    public UUID getCurriculoId() { return curriculoId; }
    public Integer getNota() { return nota; }
    public String getJustificacao() { return justificacao; }
    public String getCumpridos() { return cumpridos; }
    public String getEmFalta() { return emFalta; }
    public EstadoAvaliacao getEstado() { return estado; }
    public String getModelo() { return modelo; }
    public Instant getCriadaEm() { return criadaEm; }
}
