package pt.cvscout.vaga;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "vaga")
public class Vaga {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    private UUID id;

    @Column(name = "empresa_id", nullable = false)
    private UUID empresaId;

    @Column(nullable = false)
    private String titulo;

    @Column(nullable = false)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoVaga estado;

    @Column(name = "token_publico", nullable = false, unique = true)
    private String tokenPublico;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    /** Muda sempre que título, descrição ou requisitos mudam; invalida avaliações antigas. */
    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    @OneToMany(mappedBy = "vaga", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("tipo ASC, texto ASC")
    private List<Requisito> requisitos = new ArrayList<>();

    protected Vaga() {
    }

    public Vaga(UUID empresaId, String titulo, String descricao) {
        this.id = UUID.randomUUID();
        this.empresaId = empresaId;
        this.titulo = titulo.trim();
        this.descricao = descricao == null ? "" : descricao.trim();
        this.estado = EstadoVaga.ABERTA;
        this.tokenPublico = novoToken();
        this.criadaEm = Instant.now();
        this.atualizadaEm = this.criadaEm;
    }

    /** 16 bytes aleatórios em Base64 URL-safe sem padding = 22 caracteres. */
    private static String novoToken() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public void atualizar(String titulo, String descricao) {
        this.titulo = titulo.trim();
        this.descricao = descricao == null ? "" : descricao.trim();
        this.atualizadaEm = Instant.now();
    }

    public void substituirRequisitos(List<NovoRequisito> novos) {
        requisitos.clear();
        for (NovoRequisito n : novos) {
            requisitos.add(new Requisito(this, n.texto(), n.tipo(), n.peso()));
        }
        this.atualizadaEm = Instant.now();
    }

    public void fechar() {
        this.estado = EstadoVaga.FECHADA;
    }

    public record NovoRequisito(String texto, TipoRequisito tipo, int peso) {
    }

    public UUID getId() { return id; }
    public UUID getEmpresaId() { return empresaId; }
    public String getTitulo() { return titulo; }
    public String getDescricao() { return descricao; }
    public EstadoVaga getEstado() { return estado; }
    public String getTokenPublico() { return tokenPublico; }
    public Instant getCriadaEm() { return criadaEm; }
    public Instant getAtualizadaEm() { return atualizadaEm; }
    public List<Requisito> getRequisitos() { return requisitos; }
}
