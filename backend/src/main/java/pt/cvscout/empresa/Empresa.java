package pt.cvscout.empresa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "empresa")
public class Empresa {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(name = "retencao_meses", nullable = false)
    private int retencaoMeses;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    protected Empresa() {
    }

    public Empresa(String nome, String slug) {
        this.id = UUID.randomUUID();
        this.nome = nome;
        this.slug = slug;
        this.retencaoMeses = 12;
        this.criadaEm = Instant.now();
    }

    public UUID getId() { return id; }
    public String getNome() { return nome; }
    public String getSlug() { return slug; }
    public int getRetencaoMeses() { return retencaoMeses; }
    public Instant getCriadaEm() { return criadaEm; }

    public void setNome(String nome) { this.nome = nome; }
    public void setRetencaoMeses(int retencaoMeses) { this.retencaoMeses = retencaoMeses; }
}
