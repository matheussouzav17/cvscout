package pt.cvscout.candidato;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "formacao")
public class Formacao {

    @Id
    private UUID id;

    @Column(name = "candidato_id", nullable = false)
    private UUID candidatoId;

    @Column(nullable = false)
    private String instituicao;

    @Column(nullable = false)
    private String curso;

    private String grau;

    @Column(name = "ano_fim")
    private Integer anoFim;

    protected Formacao() {
    }

    public Formacao(UUID candidatoId, String instituicao, String curso, String grau, Integer anoFim) {
        this.id = UUID.randomUUID();
        this.candidatoId = candidatoId;
        this.instituicao = instituicao;
        this.curso = curso;
        this.grau = grau;
        this.anoFim = anoFim;
    }

    public String getInstituicao() { return instituicao; }
    public String getCurso() { return curso; }
    public String getGrau() { return grau; }
    public Integer getAnoFim() { return anoFim; }
}
