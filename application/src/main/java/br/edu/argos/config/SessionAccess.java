package br.edu.argos.config;

import br.edu.argos.auth.api.Role;
import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Decisões das regras {@code SESSION_READ} e {@code SESSION_CONDUCT} (SPEC-007, seções 7.5 e 7.6).
 * O dono vem da {@link SessionOwnerLookup} do tipo de recurso; sem implementação, nega a todos.
 */
final class SessionAccess {

  static final String RESOURCE_ID_VARIABLE = "id";

  private static final AuthorizationDecision GRANTED = new AuthorizationDecision(true);
  private static final AuthorizationDecision DENIED = new AuthorizationDecision(false);

  private final Map<SessionResource, SessionOwnerLookup> lookups;
  private final AuthorityAuthorizationManager<RequestAuthorizationContext> professor;
  private final AuthorityAuthorizationManager<RequestAuthorizationContext> coordinator;

  SessionAccess(Collection<SessionOwnerLookup> lookups, RoleHierarchy roleHierarchy) {
    this.lookups = new EnumMap<>(SessionResource.class);
    for (var lookup : lookups) {
      var previous = this.lookups.putIfAbsent(lookup.resource(), lookup);
      if (previous != null) {
        throw new IllegalStateException(
            "Mais de um SessionOwnerLookup para "
                + lookup.resource()
                + ": "
                + previous.getClass().getName()
                + " e "
                + lookup.getClass().getName());
      }
    }
    this.professor = AuthorityAuthorizationManager.hasAuthority(Role.PROFESSOR.authority());
    this.professor.setRoleHierarchy(roleHierarchy);
    this.coordinator = AuthorityAuthorizationManager.hasAuthority(Role.COORDENADOR.authority());
    this.coordinator.setRoleHierarchy(roleHierarchy);
  }

  /** Dono da sessão ou qualquer coordenador. */
  AuthorizationManager<RequestAuthorizationContext> read(SessionResource resource) {
    return (authentication, context) -> decide(authentication, context, resource, true);
  }

  /** Somente o dono da sessão, inclusive quando é coordenador. */
  AuthorizationManager<RequestAuthorizationContext> conduct(SessionResource resource) {
    return (authentication, context) -> decide(authentication, context, resource, false);
  }

  private AuthorizationResult decide(
      Supplier<? extends Authentication> authentication,
      RequestAuthorizationContext context,
      SessionResource resource,
      boolean coordinatorMayRead) {
    var professorDecision = professor.authorize(authentication, context);
    if (professorDecision == null || !professorDecision.isGranted()) {
      return DENIED;
    }
    var lookup = lookups.get(resource);
    var resourceId = parse(context.getVariables().get(RESOURCE_ID_VARIABLE));
    if (lookup == null || resourceId == null) {
      return DENIED;
    }
    var owner = lookup.findOwnerSubject(resourceId);
    if (owner.isEmpty()) {
      // Recurso inexistente: o handler da tarefa dona responde 404 (Q-04 da SPEC-007).
      return GRANTED;
    }
    if (owner.get().equals(authentication.get().getName())) {
      return GRANTED;
    }
    var coordinatorDecision =
        coordinatorMayRead ? coordinator.authorize(authentication, context) : null;
    return coordinatorDecision != null && coordinatorDecision.isGranted() ? GRANTED : DENIED;
  }

  private static UUID parse(String value) {
    if (value == null) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException exception) {
      return null;
    }
  }
}
