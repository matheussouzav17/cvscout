package pt.cvscout.vaga;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VagaRepository extends JpaRepository<Vaga, UUID> {

    List<Vaga> findByEmpresaIdOrderByCriadaEmDesc(UUID empresaId);

    /** Traz os requisitos na mesma consulta: a vaga é usada fora da transação (ranking, avaliação). */
    @EntityGraph(attributePaths = "requisitos")
    Optional<Vaga> findByIdAndEmpresaId(UUID id, UUID empresaId);

    Optional<Vaga> findByTokenPublicoAndEstado(String tokenPublico, EstadoVaga estado);
}
