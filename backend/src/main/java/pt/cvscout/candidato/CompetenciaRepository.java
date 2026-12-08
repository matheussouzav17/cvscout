package pt.cvscout.candidato;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CompetenciaRepository extends JpaRepository<Competencia, UUID> {
    List<Competencia> findByCandidatoId(UUID candidatoId);

    @Modifying
    @Query("DELETE FROM Competencia c WHERE c.candidatoId = :candidatoId")
    void apagarDoCandidato(UUID candidatoId);
}
