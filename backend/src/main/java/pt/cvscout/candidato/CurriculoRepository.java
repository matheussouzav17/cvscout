package pt.cvscout.candidato;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface CurriculoRepository extends JpaRepository<Curriculo, UUID> {

    /** Próximo currículo pendente, bloqueado para esta transação; outros processadores saltam-no. */
    @Query(value = """
            SELECT id FROM curriculo WHERE estado = 'PENDENTE'
            ORDER BY criado_em LIMIT 1 FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<UUID> bloquearProximoPendente();

    Optional<Curriculo> findFirstByCandidatoIdOrderByCriadoEmDesc(UUID candidatoId);
}
