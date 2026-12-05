package br.edu.argos.sessions.usecases;

import br.edu.argos.presets.api.BlacklistEntry;
import br.edu.argos.presets.api.PresetBlacklistSource;
import br.edu.argos.sessions.domain.BlacklistVersion;
import br.edu.argos.sessions.domain.exceptions.PresetUnavailableException;
import java.time.Instant;
import java.util.HashSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Blacklist da sessão: os itens do preset mais os sinais gerais, sempre ativos (RN-19). A sessão
 * guarda a cópia; editar o preset depois não a muda (PT-PD-08; SPEC-011, seção 7.6).
 */
@Component
class BlacklistComposer {

  private final PresetBlacklistSource source;

  BlacklistComposer(PresetBlacklistSource source) {
    this.source = source;
  }

  BlacklistVersion compose(UUID sessionId, int version, UUID presetId, Instant now) {
    var presetItems =
        source.findUsablePresetItems(presetId).orElseThrow(PresetUnavailableException::new);
    var present = new HashSet<UUID>();
    var items =
        Stream.concat(presetItems.stream(), source.generalSignals().stream())
            .filter(item -> present.add(item.id()))
            .map(BlacklistEntry::toJson)
            .collect(Collectors.joining(",", "[", "]"));
    var content = "{\"version\":" + version + ",\"items\":" + items + "}";
    return BlacklistVersion.unsigned(sessionId, version, content, now);
  }
}
