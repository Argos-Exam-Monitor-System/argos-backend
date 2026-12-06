package br.edu.argos.support;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import br.edu.argos.contract.common.ExampleValues;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Implementação falsa da porta de propriedade (SPEC-007, seção 7.6): os recursos de exemplo da T05
 * pertencem ao professor A. Qualquer outro id é um recurso inexistente. A implementação real é das
 * tarefas donas (T23 e T27). A sessão, a participação e o evento já têm a implementação real da T13
 * (SPEC-011), da T14 (SPEC-013) e da T21 (SPEC-018), que nos contextos sem banco leem os mocks de
 * {@code WithoutDatabase} ({@link ExampleEvents}).
 */
@TestConfiguration(proxyBeanMethods = false)
public class ExampleSessionOwners {

  @Bean
  SessionOwnerLookup exampleReportOwner() {
    return owner(SessionResource.REPORT, ExampleValues.REPORT);
  }

  @Bean
  SessionOwnerLookup exampleEvidenceOwner() {
    return owner(SessionResource.EVIDENCE, ExampleValues.EVIDENCE);
  }

  private static SessionOwnerLookup owner(SessionResource resource, UUID exampleId) {
    return new SessionOwnerLookup() {
      @Override
      public SessionResource resource() {
        return resource;
      }

      @Override
      public Optional<String> findOwnerSubject(UUID resourceId) {
        return exampleId.equals(resourceId) ? Optional.of(TestUsers.PROFESSOR_A) : Optional.empty();
      }
    };
  }
}
