package pt.cvscout.candidato;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CandidatoRepository extends JpaRepository<Candidato, UUID> {

    Optional<Candidato> findByEmpresaIdAndEmail(UUID empresaId, String email);

    Optional<Candidato> findByIdAndEmpresaId(UUID id, UUID empresaId);

    Optional<Candidato> findByTokenRemocao(String tokenRemocao);
}
