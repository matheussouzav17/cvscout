package pt.cvscout.candidato;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pt.cvscout.auth.TenantContext;
import pt.cvscout.comum.Validacao;
import pt.cvscout.cv.RececaoCurriculos;
import pt.cvscout.publico.PublicoController;
import pt.cvscout.vaga.VagaService;

import java.util.UUID;

@RestController
public class CandidatoController {

    private final RececaoCurriculos rececao;
    private final VagaService vagaService;
    private final CandidatoService service;

    public CandidatoController(RececaoCurriculos rececao, VagaService vagaService, CandidatoService service) {
        this.rececao = rececao;
        this.vagaService = vagaService;
        this.service = service;
    }

    /** Upload de um CV pelo recrutador (sem consentimento do candidato: a base legal é da empresa). */
    @PostMapping("/api/candidatos/upload")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public CandidatoDtos.UploadResposta upload(@RequestParam(required = false) String nome,
                                               @RequestParam(required = false) String email,
                                               @RequestParam(required = false) UUID vagaId,
                                               @RequestParam(required = false) MultipartFile ficheiro) {
        if (vagaId != null) {
            vagaService.obterDaEmpresa(vagaId);
        }
        Candidato candidato = rececao.receber(TenantContext.empresaId(), Validacao.texto(nome, "nome", 200),
                Validacao.email(email), PublicoController.bytes(ficheiro), OrigemCurriculo.UPLOAD, vagaId, null);
        return new CandidatoDtos.UploadResposta(candidato.getId());
    }

    @GetMapping("/api/candidatos")
    public CandidatoDtos.Pagina pesquisar(@RequestParam(required = false) String competencia,
                                          @RequestParam(required = false) String idioma,
                                          @RequestParam(required = false) Integer minAnosExperiencia,
                                          @RequestParam(defaultValue = "0") int pagina) {
        return service.pesquisar(competencia, idioma, minAnosExperiencia, pagina);
    }

    @GetMapping("/api/candidatos/{id}")
    public CandidatoDtos.Perfil perfil(@PathVariable UUID id) {
        return service.perfil(id);
    }

    @GetMapping("/api/candidatos/{id}/curriculo.pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"curriculo.pdf\"")
                .body(service.pdf(id));
    }

    @PutMapping("/api/vagas/{vagaId}/candidatos/{candidatoId}/decisao")
    public CandidatoDtos.DecisaoResposta decidir(@PathVariable UUID vagaId, @PathVariable UUID candidatoId,
                                                 @Valid @RequestBody CandidatoDtos.DecisaoPedido pedido) {
        return service.decidir(vagaId, candidatoId, pedido.estado());
    }

    @GetMapping("/api/painel")
    public CandidatoDtos.Painel painel() {
        return service.painel();
    }
}
