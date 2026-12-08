package pt.cvscout.candidato;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DecisaoRepository extends JpaRepository<Decisao, UUID> {

    Optional<Decisao> findByVagaIdAndCandidatoId(UUID vagaId, UUID candidatoId);

    List<Decisao> findByVagaId(UUID vagaId);

    List<Decisao> findByCandidatoId(UUID candidatoId);
}
