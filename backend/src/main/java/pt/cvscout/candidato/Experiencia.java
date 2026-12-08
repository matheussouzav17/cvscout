package pt.cvscout.candidato;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/** Guarda {@code inicio}/{@code fim} como o dia 1 do mês (a coluna é DATE). */
@Entity
@Table(name = "experiencia")
public class Experiencia {

    @Id
    private UUID id;

    @Column(name = "candidato_id", nullable = false)
    private UUID candidatoId;

    @Column(nullable = false)
    private String empresa;

    @Column(nullable = false)
    private String cargo;

    @Column(nullable = false)
    private LocalDate inicio;

    private LocalDate fim;

    private String descricao;

    protected Experiencia() {
    }

    public Experiencia(UUID candidatoId, String empresa, String cargo, LocalDate inicio, LocalDate fim, String descricao) {
        this.id = UUID.randomUUID();
        this.candidatoId = candidatoId;
        this.empresa = empresa;
        this.cargo = cargo;
        this.inicio = inicio;
        this.fim = fim;
        this.descricao = descricao;
    }

    public UUID getCandidatoId() { return candidatoId; }
    public String getEmpresa() { return empresa; }
    public String getCargo() { return cargo; }
    public LocalDate getInicio() { return inicio; }
    public LocalDate getFim() { return fim; }
    public String getDescricao() { return descricao; }
}
