package pt.cvscout.candidato;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface ExperienciaRepository extends JpaRepository<Experiencia, UUID> {
    List<Experiencia> findByCandidatoIdOrderByInicioDesc(UUID candidatoId);

    @Modifying
    @Query("DELETE FROM Experiencia e WHERE e.candidatoId = :candidatoId")
    void apagarDoCandidato(UUID candidatoId);
}
