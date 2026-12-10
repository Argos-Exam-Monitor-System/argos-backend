package br.edu.argos.presets.persistence.repositories;

import br.edu.argos.presets.persistence.entities.PresetBlacklist;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PresetBlacklistRepository
    extends JpaRepository<PresetBlacklist, UUID>, JpaSpecificationExecutor<PresetBlacklist> {

  Optional<PresetBlacklist> findByIdAndExcluidoEmIsNull(UUID id);
}
