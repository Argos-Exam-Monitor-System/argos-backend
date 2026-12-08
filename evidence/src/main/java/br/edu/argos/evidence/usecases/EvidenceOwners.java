package br.edu.argos.evidence.usecases;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.evidence.ports.EvidenceStore;
import br.edu.argos.monitoring.api.EvidenceEventDirectory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class EvidenceOwners implements SessionOwnerLookup {

  private final EvidenceStore store;
  private final EvidenceEventDirectory events;

  private final UserDirectory users;

  EvidenceOwners(EvidenceStore store, EvidenceEventDirectory events, UserDirectory users) {
    this.store = store;
    this.events = events;
    this.users = users;
  }

  @Override
  public SessionResource resource() {
    return SessionResource.EVIDENCE;
  }

  @Override
  public Optional<String> findOwnerSubject(UUID evidenceId) {
    return store
        .find(evidenceId)
        .map(
            evidence ->
                events
                    .findTeacher(evidence.eventoId())
                    .flatMap(users::findSubject)
                    .orElseThrow(
                        () ->
                            new IllegalStateException(
                                "Vínculo de propriedade da evidência ausente.")));
  }
}
