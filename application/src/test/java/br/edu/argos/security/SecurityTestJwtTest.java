package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.monitoring.ports.EventQueryStore;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.reports.ports.ReportFiles;
import br.edu.argos.reports.ports.ReportStore;
import br.edu.argos.sessions.ports.SessionStore;
import br.edu.argos.support.ExampleEvents;
import br.edu.argos.support.ExampleEvidence;
import br.edu.argos.support.ExampleParticipations;
import br.edu.argos.support.ExampleReports;
import br.edu.argos.support.ExampleRequests;
import br.edu.argos.support.ExampleSessions;
import br.edu.argos.support.TestUsers;
import br.edu.argos.support.WithoutDatabase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Os papéis da issue #7 com o {@code jwt()} do {@code spring-security-test} (seção “Como testar”).
 * O {@code jwt()} dispensa a assinatura, então aqui só vale o token válido de cada papel; tokens
 * inválidos e a matriz completa ficam no {@link ApiAuthorizationMatrixTest}. As authorities saem do
 * conversor de produção, a partir de {@code realm_access.roles}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
@WithoutDatabase
class SecurityTestJwtTest {

  @Autowired private WebApplicationContext context;
  @Autowired private JwtAuthenticationConverter converter;

  private MockMvc mvc;

  @Autowired private SessionStore sessions;
  @Autowired private UserDirectory users;
  @Autowired private ParticipationStore participations;
  @Autowired private EventQueryStore events;
  @Autowired private ReportStore reports;
  @Autowired private ReportFiles reportFiles;

  @Autowired private br.edu.argos.evidence.ports.EvidenceStore evidence;
  @Autowired private br.edu.argos.evidence.ports.EvidenceFiles evidenceFiles;
  @Autowired private br.edu.argos.monitoring.api.EvidenceEventDirectory evidenceEvents;

  @BeforeEach
  void exampleEvidence() {
    ExampleEvidence.stub(evidence, evidenceFiles, evidenceEvents, users);
  }

  @BeforeEach
  void setUp() {
    ExampleSessions.stub(sessions, users);
    ExampleParticipations.stub(participations, sessions, users);
    ExampleEvents.stub(events);
    ExampleReports.stub(reports, reportFiles);
    mvc =
        MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();
  }

  @ParameterizedTest(name = "{0} · {1} · {2} {3} → {4}")
  @CsvSource({
    "CT-002, sem token, GET, /api/v1/catalog, 401",
    "CT-091, participante, GET, /api/v1/catalog, 403",
    "CT-091, participante, GET, /api/v1/sessions/{id}, 403",
    "NFR-02, professor-a, POST, /api/v1/enrollments, 403",
    "NFR-02, participante, POST, /api/v1/enrollments, 201",
    "NFR-02, professor-a, GET, /api/v1/catalog, 200",
    "NFR-02, professor-a, GET, /api/v1/coordination/sessions, 403",
    "NFR-02, coordenador, GET, /api/v1/coordination/sessions, 200",
    "CT-069, professor-b, GET, /api/v1/sessions/{id}, 403",
    "CT-069, professor-b, GET, /api/v1/reports/{id}, 403",
    "CT-069, professor-b, GET, /api/v1/evidence/{id}/content, 403",
    "TRN-11, professor-a, GET, /api/v1/sessions/{id}, 200",
    "TRN-11, coordenador, GET, /api/v1/sessions/{id}, 200",
    "CT-092, coordenador, POST, /api/v1/sessions/{id}/end, 403",
    "CT-092, coordenador, POST, /api/v1/participations/{id}/approve, 403",
    "CT-093, coordenador, POST, /api/v1/events/{id}/reviewed, 403",
    "TRN-12, professor-a, POST, /api/v1/sessions/{id}/end, 200",
  })
  void appliesTheRoleOfEachUser(
      String officialCase, String user, String method, String template, int status)
      throws Exception {
    var operation = method + " " + template;
    var request = request(HttpMethod.valueOf(method), ExampleRequests.path(template));
    var body = ExampleRequests.body(operation);
    if (body != null) {
      request.contentType("application/json").content(body);
    }
    if (!"sem token".equals(user)) {
      request.with(token(user));
    }

    var response = mvc.perform(request).andReturn().getResponse();

    assertThat(response.getStatus()).as(officialCase).isEqualTo(status);
  }

  /** {@code jwt()} com o sub e os papéis do realm; as authorities vêm do conversor real. */
  private JwtRequestPostProcessor token(String user) {
    var subject =
        switch (user) {
          case "professor-a" -> TestUsers.PROFESSOR_A;
          case "professor-b" -> TestUsers.PROFESSOR_B;
          case "coordenador" -> TestUsers.COORDINATOR;
          case "participante" -> TestUsers.PARTICIPANT;
          default -> throw new IllegalArgumentException(user);
        };
    var role = user.startsWith("professor") ? "professor" : user;
    return jwt()
        .jwt(
            token ->
                token
                    .subject(subject)
                    .claim("typ", "Bearer")
                    .claim("realm_access", Map.of("roles", List.of(role))))
        .authorities(token -> converter.convert(token).getAuthorities());
  }
}
