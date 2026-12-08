package pt.cvscout.vaga;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pt.cvscout.comum.Normalizador;

import java.util.UUID;

@Entity
@Table(name = "requisito")
public class Requisito {

    @Id
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vaga_id")
    private Vaga vaga;

    @Column(nullable = false)
    private String texto;

    @Column(name = "texto_normalizado", nullable = false)
    private String textoNormalizado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoRequisito tipo;

    @Column(nullable = false)
    private int peso;

    protected Requisito() {
    }

    Requisito(Vaga vaga, String texto, TipoRequisito tipo, int peso) {
        this.id = UUID.randomUUID();
        this.vaga = vaga;
        this.texto = texto.trim();
        this.textoNormalizado = Normalizador.normalizar(texto);
        this.tipo = tipo;
        this.peso = peso;
    }

    public UUID getId() { return id; }
    public String getTexto() { return texto; }
    public String getTextoNormalizado() { return textoNormalizado; }
    public TipoRequisito getTipo() { return tipo; }
    public int getPeso() { return peso; }
}
