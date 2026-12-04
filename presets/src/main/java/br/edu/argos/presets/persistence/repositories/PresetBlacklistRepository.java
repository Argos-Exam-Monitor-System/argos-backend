package br.edu.argos.presets.persistence.repositories;

import br.edu.argos.presets.persistence.entities.PresetBlacklist;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PresetBlacklistRepository extends JpaRepository<PresetBlacklist, UUID> {

  List<PresetBlacklist> findAllByExcluidoEmIsNullOrderByNomeAscIdAsc();

  Optional<PresetBlacklist> findByIdAndExcluidoEmIsNull(UUID id);
}
