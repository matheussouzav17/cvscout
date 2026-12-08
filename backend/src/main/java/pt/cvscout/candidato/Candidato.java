package pt.cvscout.candidato;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Entity
@Table(name = "candidato")
public class Candidato {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    private UUID id;

    @Column(name = "empresa_id", nullable = false)
    private UUID empresaId;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String email;

    private String telefone;

    @Column(name = "consentimento_em")
    private Instant consentimentoEm;

    @Column(name = "consentimento_texto")
    private String consentimentoTexto;

    /** Depois desta data os dados são apagados (RGPD). */
    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    /** Segredo do link "apagar os meus dados" enviado ao candidato. */
    @Column(name = "token_remocao", nullable = false, unique = true)
    private String tokenRemocao;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected Candidato() {
    }

    public Candidato(UUID empresaId, String nome, String email, Instant agora, Instant expiraEm) {
        this.id = UUID.randomUUID();
        this.empresaId = empresaId;
        this.nome = nome;
        this.email = email;
        this.criadoEm = agora;
        this.expiraEm = expiraEm;
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        this.tokenRemocao = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public void registarConsentimento(String texto, Instant quando) {
        this.consentimentoTexto = texto;
        this.consentimentoEm = quando;
    }

    public void renovarExpiracao(Instant expiraEm) {
        this.expiraEm = expiraEm;
    }

    public void setNome(String nome) { this.nome = nome; }
    public void setTelefone(String telefone) { this.telefone = telefone; }

    public UUID getId() { return id; }
    public UUID getEmpresaId() { return empresaId; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getTelefone() { return telefone; }
    public Instant getConsentimentoEm() { return consentimentoEm; }
    public String getConsentimentoTexto() { return consentimentoTexto; }
    public Instant getExpiraEm() { return expiraEm; }
    public String getTokenRemocao() { return tokenRemocao; }
    public Instant getCriadoEm() { return criadoEm; }
}
