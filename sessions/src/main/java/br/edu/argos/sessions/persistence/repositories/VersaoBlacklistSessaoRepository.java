package br.edu.argos.sessions.persistence.repositories;

import br.edu.argos.sessions.persistence.entities.VersaoBlacklistSessao;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VersaoBlacklistSessaoRepository
    extends JpaRepository<VersaoBlacklistSessao, UUID> {

  Optional<VersaoBlacklistSessao> findBySessaoIdAndVersao(UUID sessaoId, int versao);
}
