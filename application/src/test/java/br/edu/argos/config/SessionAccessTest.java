package br.edu.argos.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;

/** Duas implementações para o mesmo tipo de recurso impedem a aplicação de subir (seção 7.6). */
class SessionAccessTest {

  @Test
  void rejectsTwoLookupsForTheSameResource() {
    var hierarchy = RoleHierarchyImpl.fromHierarchy("");

    assertThatThrownBy(() -> new SessionAccess(List.of(lookup(), lookup()), hierarchy))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("SESSION");
  }

  private static SessionOwnerLookup lookup() {
    return new SessionOwnerLookup() {
      @Override
      public SessionResource resource() {
        return SessionResource.SESSION;
      }

      @Override
      public Optional<String> findOwnerSubject(UUID resourceId) {
        return Optional.empty();
      }
    };
  }
}
