package pt.cvscout.publico;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pt.cvscout.candidato.Candidato;
import pt.cvscout.candidato.OrigemCurriculo;
import pt.cvscout.comum.ApiException;
import pt.cvscout.comum.NaoEncontradoException;
import pt.cvscout.comum.Validacao;
import pt.cvscout.cv.RececaoCurriculos;
import pt.cvscout.empresa.Empresa;
import pt.cvscout.empresa.EmpresaRepository;
import pt.cvscout.rgpd.EmailSender;
import pt.cvscout.rgpd.TextosLegais;
import pt.cvscout.vaga.EstadoVaga;
import pt.cvscout.vaga.Vaga;
import pt.cvscout.vaga.VagaRepository;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Endpoints sem autenticação usados pelos candidatos. */
@RestController
@RequestMapping("/api/publico")
public class PublicoController {

    private final VagaRepository vagas;
    private final EmpresaRepository empresas;
    private final RececaoCurriculos rececao;
    private final EmailSender emailSender;
    private final String frontendUrl;

    public PublicoController(VagaRepository vagas, EmpresaRepository empresas, RececaoCurriculos rececao,
                             EmailSender emailSender, @Value("${cvscout.frontend-url}") String frontendUrl) {
        this.vagas = vagas;
        this.empresas = empresas;
        this.rececao = rececao;
        this.emailSender = emailSender;
        this.frontendUrl = frontendUrl;
    }

    @GetMapping("/vagas/{token}")
    @Transactional(readOnly = true)
    public PublicoDtos.VagaPublica vaga(@PathVariable String token) {
        Vaga vaga = vagaAberta(token);
        Empresa empresa = empresas.findById(vaga.getEmpresaId()).orElseThrow();
        return new PublicoDtos.VagaPublica(vaga.getTitulo(), vaga.getDescricao(), empresa.getNome(),
                vaga.getRequisitos().stream()
                        .map(r -> new PublicoDtos.RequisitoPublico(r.getTexto(), r.getTipo())).toList(),
                TextosLegais.AVISO_IA,
                TextosLegais.consentimento(empresa.getNome(), empresa.getRetencaoMeses()));
    }

    @PostMapping("/vagas/{token}/candidaturas")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public PublicoDtos.Mensagem candidatar(@PathVariable String token,
                                           @RequestParam(required = false) String nome,
                                           @RequestParam(required = false) String email,
                                           @RequestParam(required = false) Boolean consentimento,
                                           @RequestParam(required = false) MultipartFile ficheiro) {
        Vaga vaga = vagaAberta(token);
        if (!Boolean.TRUE.equals(consentimento)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "consentimento_obrigatorio",
                    "É necessário aceitar o tratamento de dados para se candidatar.");
        }
        String nomeValido = Validacao.texto(nome, "nome", 200);
        String emailValido = Validacao.email(email);
        Empresa empresa = empresas.findById(vaga.getEmpresaId()).orElseThrow();

        Candidato candidato = rececao.receber(empresa.getId(), nomeValido, emailValido, bytes(ficheiro),
                OrigemCurriculo.LINK, vaga.getId(),
                TextosLegais.consentimento(empresa.getNome(), empresa.getRetencaoMeses()));

        emailSender.enviar(candidato.getEmail(), "Candidatura recebida: " + vaga.getTitulo(), """
                Olá %s,

                Recebemos a sua candidatura para "%s" (%s).

                %s

                Para apagar os seus dados a qualquer momento: %s/remocao/%s
                """.formatted(nomeValido, vaga.getTitulo(), empresa.getNome(), TextosLegais.AVISO_IA,
                frontendUrl, candidato.getTokenRemocao()));
        return new PublicoDtos.Mensagem("Recebemos a sua candidatura.");
    }

    private Vaga vagaAberta(String token) {
        return vagas.findByTokenPublicoAndEstado(token, EstadoVaga.ABERTA)
                .orElseThrow(() -> new NaoEncontradoException("vaga_indisponivel"));
    }

    /** Bytes do ficheiro enviado; vazio se não veio ficheiro (o validador do PDF recusa-o). */
    public static byte[] bytes(MultipartFile ficheiro) {
        if (ficheiro == null) {
            return new byte[0];
        }
        try {
            return ficheiro.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
