package pt.cvscout.ranking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, UUID> {

    List<Avaliacao> findByVagaId(UUID vagaId);

    Optional<Avaliacao> findByVagaIdAndCandidatoId(UUID vagaId, UUID candidatoId);

    List<Avaliacao> findByCandidatoId(UUID candidatoId);
}
