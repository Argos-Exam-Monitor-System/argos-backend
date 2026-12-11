package br.edu.argos.security;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.monitoring.ports.EventQueryStore;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.presets.domain.AuthorType;
import br.edu.argos.presets.domain.CatalogCategory;
import br.edu.argos.presets.domain.CatalogItem;
import br.edu.argos.presets.domain.Preset;
import br.edu.argos.presets.domain.PresetItem;
import br.edu.argos.presets.ports.CatalogStore;
import br.edu.argos.presets.ports.PresetStore;
import br.edu.argos.reports.ports.ReportFiles;
import br.edu.argos.reports.ports.ReportStore;
import br.edu.argos.sessions.ports.SessionStore;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.ExampleEvents;
import br.edu.argos.support.ExampleEvidence;
import br.edu.argos.support.ExampleParticipations;
import br.edu.argos.support.ExampleReports;
import br.edu.argos.support.ExampleRequests;
import br.edu.argos.support.ExampleSessions;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestUsers;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Matriz rota → regra guiada pelo {@code docs/openapi/openapi.json} (SPEC-007, seções 7.5 e 9).
 * Cada operação do documento precisa de uma linha em {@link #MATRIX}; uma operação nova sem regra
 * faz {@link #everyDocumentedOperationHasARule()} falhar. A tabela é uma cópia independente da
 * spec, e não a tabela de produção, para que um erro de configuração apareça aqui.
 *
 * <p>Com {@link ExampleEvidence} e {@link ExampleSessions}, os recursos de exemplo pertencem ao
 * professor A: CT-069, CT-092 e CT-093 verificam a regra de rota. A sessão usa a porta real da T13
 * sobre o {@code SessionStore} mockado; o caso completo com banco está no {@code
 * SessionsApiIntegrationTest} (SPEC-011).
 *
 * <p>As rotas de catálogo e presets já têm a implementação da T12, que depende do banco. Aqui as
 * portas com banco são mocks ({@code WithoutDatabase}) que devolvem o preset de exemplo, de que
 * todo chamador é o autor: a matriz verifica só a regra de rota. As regras de autoria, cópia e
 * exclusão são verificadas com PostgreSQL em {@code PresetsApiIntegrationTest} (SPEC-010).
 */
class ApiAuthorizationMatrixTest extends ApiHttpTest {

  enum Rule {
    PARTICIPANT,
    DASHBOARD,
    SESSION_READ,
    SESSION_CONDUCT,
    COORDINATION,
    REPORT_DATA,
    CLOSED,
    /** Rota pública que não lê o header Authorization: o JWKS (SPEC-014, seção 7.7). */
    PUBLIC
  }

  enum Caller {
    NO_TOKEN(false),
    OTHER_KEY(false),
    EXPIRED(false),
    OTHER_ISSUER(false),
    MALFORMED(false),
    NO_SUBJECT(false),
    ID_TOKEN(false),
    OTHER_CLIENT(false),
    NO_ARGOS_ROLE(true),
    PARTICIPANT(true),
    PROFESSOR_A(true),
    PROFESSOR_B(true),
    COORDINATOR(true),
    COORDINATOR_OWNER(true);

    private final boolean validToken;

    Caller(boolean validToken) {
      this.validToken = validToken;
    }
  }

  enum Outcome {
    SUCCESS,
    UNAUTHORIZED,
    FORBIDDEN
  }

  /** Seção 7.5 da SPEC-007, uma linha por operação do {@code openapi.json}. */
  static final Map<String, Rule> MATRIX =
      Map.ofEntries(
          entry("POST /api/v1/enrollments", Rule.PARTICIPANT),
          entry("POST /api/v1/connections/{id}/heartbeat", Rule.PARTICIPANT),
          entry("POST /api/v1/connections/{id}/events", Rule.PARTICIPANT),
          entry("POST /api/v1/participations/{id}/leave", Rule.PARTICIPANT),
          entry("GET /api/v1/catalog", Rule.DASHBOARD),
          entry("GET /api/v1/presets", Rule.DASHBOARD),
          entry("POST /api/v1/presets", Rule.DASHBOARD),
          entry("GET /api/v1/presets/{id}", Rule.DASHBOARD),
          entry("PUT /api/v1/presets/{id}", Rule.DASHBOARD),
          entry("POST /api/v1/presets/{id}/copy", Rule.DASHBOARD),
          entry("DELETE /api/v1/presets/{id}", Rule.DASHBOARD),
          entry("GET /api/v1/sessions", Rule.DASHBOARD),
          entry("POST /api/v1/sessions", Rule.DASHBOARD),
          entry("GET /api/v1/sessions/{id}", Rule.SESSION_READ),
          entry("PATCH /api/v1/sessions/{id}", Rule.SESSION_CONDUCT),
          entry("POST /api/v1/sessions/{id}/code", Rule.SESSION_CONDUCT),
          entry("POST /api/v1/sessions/{id}/start", Rule.SESSION_CONDUCT),
          entry("POST /api/v1/sessions/{id}/end", Rule.SESSION_CONDUCT),
          entry("PATCH /api/v1/sessions/{id}/deadline", Rule.SESSION_CONDUCT),
          entry("GET /api/v1/sessions/{id}/participations", Rule.SESSION_READ),
          entry("POST /api/v1/participations/{id}/approve", Rule.SESSION_CONDUCT),
          entry("POST /api/v1/participations/{id}/reject", Rule.SESSION_CONDUCT),
          entry("POST /api/v1/participations/{id}/remove", Rule.SESSION_CONDUCT),
          entry(
              "POST /api/v1/participations/{id}/connections/{connectionId}/authorize",
              Rule.SESSION_CONDUCT),
          entry("GET /api/v1/sessions/{id}/events", Rule.SESSION_READ),
          entry("POST /api/v1/events/{id}/reviewed", Rule.SESSION_CONDUCT),
          entry("GET /api/v1/sessions/{id}/stream", Rule.SESSION_READ),
          entry("POST /api/v1/sessions/{id}/reports", Rule.SESSION_READ),
          entry("GET /api/v1/sessions/{id}/reports", Rule.SESSION_READ),
          entry("GET /api/v1/reports/{id}", Rule.SESSION_READ),
          entry("GET /api/v1/reports/{id}/download", Rule.SESSION_READ),
          entry("GET /api/v1/evidence/{id}/content", Rule.SESSION_READ),
          entry("GET /api/v1/coordination/sessions", Rule.COORDINATION),
          entry("GET /api/v1/audit", Rule.COORDINATION),
          entry("GET /api/v1/internal/sessions/{id}/report-data", Rule.REPORT_DATA),
          entry(
              "GET /api/v1/internal/sessions/{id}/participations/{participationId}/report-data",
              Rule.REPORT_DATA),
          entry("GET /.well-known/jwks.json", Rule.PUBLIC));

  /** Quem passa em cada regra, entre os chamadores com token válido (seção 7.5). */
  static final Map<Rule, Set<Caller>> ALLOWED =
      Map.of(
          Rule.PARTICIPANT,
          EnumSet.of(Caller.PARTICIPANT),
          Rule.DASHBOARD,
          EnumSet.of(
              Caller.PROFESSOR_A, Caller.PROFESSOR_B, Caller.COORDINATOR, Caller.COORDINATOR_OWNER),
          Rule.SESSION_READ,
          EnumSet.of(Caller.PROFESSOR_A, Caller.COORDINATOR, Caller.COORDINATOR_OWNER),
          Rule.SESSION_CONDUCT,
          EnumSet.of(Caller.PROFESSOR_A, Caller.COORDINATOR_OWNER),
          Rule.COORDINATION,
          EnumSet.of(Caller.COORDINATOR, Caller.COORDINATOR_OWNER),
          Rule.CLOSED,
          EnumSet.noneOf(Caller.class),
          Rule.PUBLIC,
          EnumSet.allOf(Caller.class));

  @Autowired private UserDirectory users;
  @Autowired private PresetStore presets;
  @Autowired private CatalogStore catalog;
  @Autowired private SessionStore sessions;
  @Autowired private ParticipationStore participations;
  @Autowired private EventQueryStore events;
  @Autowired private ReportStore reports;
  @Autowired private ReportFiles reportFiles;
  @Autowired private br.edu.argos.audit.persistence.AuditRepository audit;

  @DynamicPropertySource
  static void reportDataKey(DynamicPropertyRegistry registry) {
    var key = UUID.randomUUID().toString();
    registry.add("ARGOS_REPORT_DATA_API_KEY", () -> key);
  }

  @Autowired private br.edu.argos.evidence.ports.EvidenceStore evidence;
  @Autowired private br.edu.argos.evidence.ports.EvidenceFiles evidenceFiles;
  @Autowired private br.edu.argos.monitoring.api.EvidenceEventDirectory evidenceEvents;

  @BeforeEach
  void exampleEvidence() {
    ExampleEvidence.stub(evidence, evidenceFiles, evidenceEvents, users);
  }

  @BeforeEach
  void examplePresets() {
    when(audit.find(any(), any(), any(), anyInt(), anyInt()))
        .thenReturn(
            org.springframework.data.domain.Page.empty(
                org.springframework.data.domain.PageRequest.of(0, 50)));
    var author = new UserSummary(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME);
    var item =
        new CatalogItem(
            ExampleValues.CATALOG_ITEM, "Programa de IA Exemplo", CatalogCategory.PROGRAM, "{}");
    var preset =
        new Preset(
            ExampleValues.PRESET,
            "Programação sem IA",
            AuthorType.TEACHER,
            author.id(),
            null,
            List.of(new PresetItem(ExampleValues.PRESET_ITEM, item.id(), null)),
            ExampleValues.at(ExampleValues.CREATED_AT),
            null,
            null);
    when(users.registerCurrentUser()).thenReturn(Optional.of(author));
    when(users.findByIds(any())).thenReturn(Map.of(author.id(), author));
    when(catalog.findAllActive()).thenReturn(List.of(item));
    when(catalog.findActiveByIds(any())).thenReturn(Map.of(item.id(), item));
    when(catalog.findByIds(any())).thenReturn(Map.of(item.id(), item));
    when(presets.findAvailable(
            any(br.edu.argos.presets.ports.PresetFilter.class),
            org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyInt()))
        .thenReturn(new br.edu.argos.presets.ports.PresetPage(List.of(preset), 0, 50, 1, 1));
    when(presets.findAvailable(ExampleValues.PRESET)).thenReturn(Optional.of(preset));
    ExampleSessions.stub(sessions, users);
    ExampleParticipations.stub(participations, sessions, users);
    ExampleEvents.stub(events);
    ExampleReports.stub(reports, reportFiles);
  }

  @Test
  void everyDocumentedOperationHasARule() {
    assertThat(new TreeSet<>(MATRIX.keySet())).isEqualTo(documentedOperations());
  }

  @TestFactory
  Stream<DynamicTest> appliesTheRuleOfEveryDocumentedOperation() {
    var tests = new ArrayList<DynamicTest>();
    for (var operation : documentedOperations()) {
      var rule = MATRIX.get(operation);
      for (var caller : Caller.values()) {
        var outcome = expected(rule, caller);
        tests.add(
            DynamicTest.dynamicTest(
                caseOf(operation, rule, caller) + " · " + caller + " · " + operation,
                () -> verify(operation, caller, outcome)));
      }
    }
    return tests.stream();
  }

  @Test
  void unknownSessionResourceReachesTheHandler() throws Exception {
    // Q-04: a porta responde vazio, e o handler da T13 responde 404 (SPEC-011).
    var response =
        send("GET", "/api/v1/sessions/" + UUID.randomUUID(), token(Caller.PROFESSOR_B), null);

    assertThat(response.statusCode()).isEqualTo(404);
  }

  @Test
  void deniesResourceIdThatIsNotAUuid() throws Exception {
    var response = send("GET", "/api/v1/sessions/nao-e-uuid", token(Caller.PROFESSOR_A), null);

    assertThat(response.statusCode()).isEqualTo(403);
  }

  @Test
  void deniesApiRouteOutsideTheMatrix() throws Exception {
    assertThat(send("GET", "/api/v1/nao-documentada", null, null).statusCode()).isEqualTo(401);
    assertThat(send("GET", "/api/v1/nao-documentada", token(Caller.COORDINATOR), null).statusCode())
        .isEqualTo(403);
    assertThat(send("DELETE", "/api/v1/catalog", token(Caller.COORDINATOR), null).statusCode())
        .isEqualTo(403);
  }

  @Test
  void answersProblemJsonEvenWhenTheClientAcceptsOnlyAnotherType() throws Exception {
    var stream =
        send(
            "GET",
            ExampleRequests.path("/api/v1/sessions/{id}/stream"),
            null,
            null,
            Map.of("Accept", "text/event-stream"));
    var pdf =
        send(
            "GET",
            ExampleRequests.path("/api/v1/reports/{id}/download"),
            token(Caller.PROFESSOR_B),
            null,
            Map.of("Accept", "application/pdf"));

    assertThat(stream.statusCode()).isEqualTo(401);
    assertThat(stream.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    assertThat(pdf.statusCode()).isEqualTo(403);
    assertThat(pdf.headers().firstValue("Content-Type")).hasValue("application/problem+json");
  }

  @Test
  void keepsTheApiStateless() throws Exception {
    var response = send("GET", "/api/v1/catalog", token(Caller.PROFESSOR_A), null);

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.headers().allValues("Set-Cookie")).isEmpty();
  }

  static Outcome expected(Rule rule, Caller caller) {
    if (rule == Rule.REPORT_DATA) {
      return Outcome.UNAUTHORIZED;
    }
    if (rule == Rule.CLOSED) {
      return Outcome.FORBIDDEN;
    }
    if (rule == Rule.PUBLIC) {
      return Outcome.SUCCESS;
    }
    if (!caller.validToken) {
      return Outcome.UNAUTHORIZED;
    }
    return ALLOWED.get(rule).contains(caller) ? Outcome.SUCCESS : Outcome.FORBIDDEN;
  }

  private void verify(String operation, Caller caller, Outcome outcome) throws Exception {
    var parts = operation.split(" ", 2);
    var path = ExampleRequests.path(parts[1]);
    var response = send(parts[0], path, token(caller), ExampleRequests.body(operation));
    var responses =
        savedDocument().path("paths").path(parts[1]).path(parts[0].toLowerCase()).path("responses");

    switch (outcome) {
      case SUCCESS -> {
        var documented = new TreeSet<String>();
        responses.propertyNames().stream()
            .filter(code -> code.startsWith("2"))
            .forEach(documented::add);
        assertThat(String.valueOf(response.statusCode())).isIn(documented);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
            .doesNotContain("problem");
      }
      case UNAUTHORIZED -> {
        assertThat(response.statusCode()).isEqualTo(401);
        assertProblem(response, responses.path("401"), path);
        assertThat(response.headers().allValues("WWW-Authenticate"))
            .containsExactly(
                MATRIX.get(operation) == Rule.REPORT_DATA
                    ? "ApiKey"
                    : caller == Caller.NO_TOKEN ? "Bearer" : "Bearer error=\"invalid_token\"");
      }
      case FORBIDDEN -> {
        assertThat(response.statusCode()).isEqualTo(403);
        // As rotas fechadas não documentam 403; o formato é o mesmo das demais.
        var documented =
            responses.has("403")
                ? responses.path("403")
                : savedDocument()
                    .path("paths")
                    .path("/api/v1/catalog")
                    .path("get")
                    .path("responses")
                    .path("403");
        assertProblem(response, documented, path);
        assertThat(response.headers().firstValue("WWW-Authenticate")).isEmpty();
      }
    }
  }

  /** Corpo igual ao exemplo publicado, com {@code instance} igual ao caminho chamado. */
  private static void assertProblem(
      HttpResponse<String> response, JsonNode documentedResponse, String path) {
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    var expected =
        (ObjectNode)
            documentedResponse.path("content").path("application/problem+json").path("example");
    assertThat(expected.isEmpty()).as("exemplo publicado").isFalse();
    var copy = expected.deepCopy();
    copy.put("instance", path);
    // Nenhum dado de exemplo vaza: o corpo é exatamente o ProblemDetail publicado.
    assertThat(json(response.body())).isEqualTo(copy);
  }

  static String token(Caller caller) {
    var issuer = FakeIssuer.shared();
    return switch (caller) {
      case NO_TOKEN -> null;
      case OTHER_KEY -> issuer.accessTokenSignedWithAnotherKey(TestUsers.PROFESSOR_A, "professor");
      case EXPIRED ->
          issuer.accessToken(
              claims ->
                  claims
                      .issueTime(Date.from(Instant.now().minus(Duration.ofMinutes(30))))
                      .expirationTime(Date.from(Instant.now().minus(Duration.ofMinutes(10)))));
      case OTHER_ISSUER ->
          issuer.accessToken(claims -> claims.issuer("http://localhost:8081/realms/outro"));
      case MALFORMED -> "nao-e-um-jwt";
      case NO_SUBJECT -> issuer.accessToken(claims -> claims.subject(null));
      case ID_TOKEN -> issuer.accessToken(claims -> claims.claim("typ", "ID"));
      // Token de outro client do realm, por exemplo o console "account" (revisão 1.1.0).
      case OTHER_CLIENT -> issuer.accessToken(claims -> claims.claim("azp", "account"));
      case NO_ARGOS_ROLE -> issuer.accessToken(TestUsers.NO_ROLE, null);
      case PARTICIPANT ->
          issuer.accessToken(
              TestUsers.PARTICIPANT, TestUsers.PARTICIPANT_REGISTRATION, "participante");
      case PROFESSOR_A ->
          issuer.accessToken(
              TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "professor");
      case PROFESSOR_B ->
          issuer.accessToken(
              TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, "professor");
      // Só o papel coordenador: o acesso de professor vem da hierarquia (RN-23).
      case COORDINATOR ->
          issuer.accessToken(
              TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, "coordenador");
      case COORDINATOR_OWNER ->
          issuer.accessToken(
              TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "coordenador");
    };
  }

  /** Caso oficial que a combinação verifica (seção 9.4), ou NFR-02 nas demais. */
  private static String caseOf(String operation, Rule rule, Caller caller) {
    if (rule == Rule.REPORT_DATA) {
      return "CT-118";
    }
    var dashboard = rule != Rule.PARTICIPANT && rule != Rule.CLOSED && rule != Rule.PUBLIC;
    var session = rule == Rule.SESSION_READ || rule == Rule.SESSION_CONDUCT;
    if (!caller.validToken && dashboard) {
      return "CT-002";
    }
    if (caller == Caller.PARTICIPANT && dashboard) {
      return "CT-091";
    }
    if (caller == Caller.PROFESSOR_B && session) {
      return "CT-069";
    }
    if (caller == Caller.COORDINATOR && rule == Rule.SESSION_CONDUCT) {
      return operation.endsWith("/reviewed") ? "CT-093/TRN-12" : "CT-092/TRN-12";
    }
    if (caller == Caller.COORDINATOR && rule == Rule.SESSION_READ) {
      return "TRN-11";
    }
    return "NFR-02";
  }

  private static Set<String> documentedOperations() {
    var operations = new TreeSet<String>();
    savedDocument()
        .path("paths")
        .properties()
        .forEach(
            path ->
                path.getValue()
                    .propertyNames()
                    .forEach(method -> operations.add(method.toUpperCase() + " " + path.getKey())));
    return operations;
  }

  static List<String> operationsWith(Rule... rules) {
    var wanted = Set.of(rules);
    return MATRIX.entrySet().stream()
        .filter(entry -> wanted.contains(entry.getValue()))
        .map(Map.Entry::getKey)
        .sorted()
        .toList();
  }
}
