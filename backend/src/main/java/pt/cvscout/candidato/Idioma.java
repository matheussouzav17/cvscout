package pt.cvscout.candidato;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pt.cvscout.comum.Normalizador;

import java.util.UUID;

@Entity
@Table(name = "idioma")
public class Idioma {

    @Id
    private UUID id;

    @Column(name = "candidato_id", nullable = false)
    private UUID candidatoId;

    @Column(nullable = false)
    private String nome;

    @Column(name = "nome_normalizado", nullable = false)
    private String nomeNormalizado;

    @Column(nullable = false)
    private String nivel;

    protected Idioma() {
    }

    public Idioma(UUID candidatoId, String nome, String nivel) {
        this.id = UUID.randomUUID();
        this.candidatoId = candidatoId;
        this.nome = nome;
        this.nomeNormalizado = Normalizador.normalizar(nome);
        this.nivel = nivel;
    }

    public String getNome() { return nome; }
    public String getNivel() { return nivel; }
}
