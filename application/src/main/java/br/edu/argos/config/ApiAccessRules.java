package br.edu.argos.config;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import br.edu.argos.auth.api.SessionResource;
import java.util.List;
import org.springframework.http.HttpMethod;

/**
 * Matriz rota → regra das operações {@code /api/**} (SPEC-007, seção 7.5). Uma operação sem linha
 * cai em {@code denyAll}. As rotas internas ficam na cadeia de rotas fechadas, e o JWKS público na
 * cadeia própria (SPEC-014); nenhum dos dois aparece aqui.
 */
final class ApiAccessRules {

  /** Regras da seção 7.5. */
  enum Access {
    /** Papel participante. */
    PARTICIPANT,
    /** Professor ou coordenador, sem verificação de dono. */
    DASHBOARD,
    /** Professor dono da sessão ou qualquer coordenador. */
    SESSION_READ,
    /** Somente o professor dono da sessão; o coordenador só nas próprias. */
    SESSION_CONDUCT,
    /** Papel coordenador. */
    COORDINATION
  }

  record Rule(HttpMethod method, String path, Access access, SessionResource resource) {}

  static final List<Rule> RULES =
      List.of(
          // Cliente.
          rule(POST, "/api/v1/enrollments", Access.PARTICIPANT),
          rule(POST, "/api/v1/connections/{id}/heartbeat", Access.PARTICIPANT),
          rule(POST, "/api/v1/connections/{id}/events", Access.PARTICIPANT),
          rule(POST, "/api/v1/participations/{id}/leave", Access.PARTICIPANT),
          // Dashboard sem dono.
          rule(GET, "/api/v1/catalog", Access.DASHBOARD),
          rule(GET, "/api/v1/presets", Access.DASHBOARD),
          rule(POST, "/api/v1/presets", Access.DASHBOARD),
          rule(GET, "/api/v1/presets/{id}", Access.DASHBOARD),
          rule(PUT, "/api/v1/presets/{id}", Access.DASHBOARD),
          rule(POST, "/api/v1/presets/{id}/copy", Access.DASHBOARD),
          rule(DELETE, "/api/v1/presets/{id}", Access.DASHBOARD),
          rule(GET, "/api/v1/sessions", Access.DASHBOARD),
          rule(POST, "/api/v1/sessions", Access.DASHBOARD),
          // Leitura de recurso de sessão.
          session(GET, "/api/v1/sessions/{id}", Access.SESSION_READ, SessionResource.SESSION),
          session(
              GET,
              "/api/v1/sessions/{id}/participations",
              Access.SESSION_READ,
              SessionResource.SESSION),
          session(
              GET, "/api/v1/sessions/{id}/events", Access.SESSION_READ, SessionResource.SESSION),
          session(
              GET, "/api/v1/sessions/{id}/stream", Access.SESSION_READ, SessionResource.SESSION),
          session(
              POST, "/api/v1/sessions/{id}/reports", Access.SESSION_READ, SessionResource.SESSION),
          session(
              GET, "/api/v1/sessions/{id}/reports", Access.SESSION_READ, SessionResource.SESSION),
          session(GET, "/api/v1/reports/{id}", Access.SESSION_READ, SessionResource.REPORT),
          session(
              GET, "/api/v1/reports/{id}/download", Access.SESSION_READ, SessionResource.REPORT),
          session(
              GET, "/api/v1/evidence/{id}/content", Access.SESSION_READ, SessionResource.EVIDENCE),
          // Condução da sessão.
          session(PATCH, "/api/v1/sessions/{id}", Access.SESSION_CONDUCT, SessionResource.SESSION),
          session(
              POST, "/api/v1/sessions/{id}/code", Access.SESSION_CONDUCT, SessionResource.SESSION),
          session(
              POST, "/api/v1/sessions/{id}/start", Access.SESSION_CONDUCT, SessionResource.SESSION),
          session(
              POST, "/api/v1/sessions/{id}/end", Access.SESSION_CONDUCT, SessionResource.SESSION),
          session(
              PATCH,
              "/api/v1/sessions/{id}/deadline",
              Access.SESSION_CONDUCT,
              SessionResource.SESSION),
          session(
              POST,
              "/api/v1/participations/{id}/approve",
              Access.SESSION_CONDUCT,
              SessionResource.PARTICIPATION),
          session(
              POST,
              "/api/v1/participations/{id}/reject",
              Access.SESSION_CONDUCT,
              SessionResource.PARTICIPATION),
          session(
              POST,
              "/api/v1/participations/{id}/remove",
              Access.SESSION_CONDUCT,
              SessionResource.PARTICIPATION),
          session(
              POST,
              "/api/v1/participations/{id}/connections/{connectionId}/authorize",
              Access.SESSION_CONDUCT,
              SessionResource.PARTICIPATION),
          session(
              POST, "/api/v1/events/{id}/reviewed", Access.SESSION_CONDUCT, SessionResource.EVENT),
          // Coordenação.
          rule(GET, "/api/v1/coordination/sessions", Access.COORDINATION),
          rule(GET, "/api/v1/audit", Access.COORDINATION));

  private ApiAccessRules() {}

  private static Rule rule(HttpMethod method, String path, Access access) {
    return new Rule(method, path, access, null);
  }

  private static Rule session(
      HttpMethod method, String path, Access access, SessionResource resource) {
    return new Rule(method, path, access, resource);
  }
}
