package pt.cvscout.candidato;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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
@RequestMapping("/api/candidatos")
public class CandidatoController {

    private final RececaoCurriculos rececao;
    private final VagaService vagaService;

    public CandidatoController(RececaoCurriculos rececao, VagaService vagaService) {
        this.rececao = rececao;
        this.vagaService = vagaService;
    }

    /** Upload de um CV pelo recrutador (sem consentimento do candidato: a base legal é da empresa). */
    @PostMapping("/upload")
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
}
