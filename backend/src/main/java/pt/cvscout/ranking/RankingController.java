package pt.cvscout.ranking;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/vagas/{vagaId}")
public class RankingController {

    private final RankingService service;

    public RankingController(RankingService service) {
        this.service = service;
    }

    @GetMapping("/ranking")
    public RankingDtos.RankingResposta ranking(@PathVariable UUID vagaId,
                                               @RequestParam(defaultValue = "false") boolean recalcular) {
        return service.ranking(vagaId, recalcular);
    }

    @PostMapping("/candidatos/{candidatoId}/avaliar")
    public RankingDtos.Avaliado avaliar(@PathVariable UUID vagaId, @PathVariable UUID candidatoId) {
        return service.avaliarCandidato(vagaId, candidatoId);
    }
}
