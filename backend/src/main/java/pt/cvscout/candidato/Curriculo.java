package pt.cvscout.candidato;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "curriculo")
public class Curriculo {

    @Id
    private UUID id;

    @Column(name = "candidato_id", nullable = false)
    private UUID candidatoId;

    @Column(name = "empresa_id", nullable = false)
    private UUID empresaId;

    @Column(name = "vaga_id")
    private UUID vagaId;

    @Basic(fetch = FetchType.LAZY)
    @Column(nullable = false)
    private byte[] ficheiro;

    private String texto;

    @JdbcTypeCode(SqlTypes.JSON)
    private String dados;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoCurriculo estado;

    @Column(name = "erro_mensagem")
    private String erroMensagem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrigemCurriculo origem;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected Curriculo() {
    }

    public Curriculo(Candidato candidato, UUID vagaId, byte[] ficheiro, OrigemCurriculo origem, Instant agora) {
        this.id = UUID.randomUUID();
        this.candidatoId = candidato.getId();
        this.empresaId = candidato.getEmpresaId();
        this.vagaId = vagaId;
        this.ficheiro = ficheiro;
        this.origem = origem;
        this.estado = EstadoCurriculo.PENDENTE;
        this.criadoEm = agora;
    }

    public void marcarProcessado(String texto, String dadosJson) {
        this.texto = texto;
        this.dados = dadosJson;
        this.estado = EstadoCurriculo.PROCESSADO;
        this.erroMensagem = null;
    }

    public void marcarErro(String mensagem) {
        this.estado = EstadoCurriculo.ERRO;
        this.erroMensagem = mensagem;
    }

    public UUID getId() { return id; }
    public UUID getCandidatoId() { return candidatoId; }
    public UUID getEmpresaId() { return empresaId; }
    public UUID getVagaId() { return vagaId; }
    public byte[] getFicheiro() { return ficheiro; }
    public String getTexto() { return texto; }
    public String getDados() { return dados; }
    public EstadoCurriculo getEstado() { return estado; }
    public String getErroMensagem() { return erroMensagem; }
    public OrigemCurriculo getOrigem() { return origem; }
    public Instant getCriadoEm() { return criadoEm; }
}
