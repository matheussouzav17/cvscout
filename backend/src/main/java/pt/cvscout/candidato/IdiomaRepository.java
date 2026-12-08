package pt.cvscout.candidato;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface IdiomaRepository extends JpaRepository<Idioma, UUID> {
    List<Idioma> findByCandidatoId(UUID candidatoId);

    @Modifying
    @Query("DELETE FROM Idioma i WHERE i.candidatoId = :candidatoId")
    void apagarDoCandidato(UUID candidatoId);
}
