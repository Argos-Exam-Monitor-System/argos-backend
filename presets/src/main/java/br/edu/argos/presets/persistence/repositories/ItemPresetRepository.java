package br.edu.argos.presets.persistence.repositories;

import br.edu.argos.presets.persistence.entities.ItemPreset;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemPresetRepository extends JpaRepository<ItemPreset, UUID> {

  List<ItemPreset> findAllByPresetIdIn(Collection<UUID> presetIds);
}
