package br.edu.argos.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.ports.SessionStore;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.ExampleParticipations;
import br.edu.argos.support.ExampleRequests;
import br.edu.argos.support.ExampleSessions;
import br.edu.argos.support.WithoutDatabase;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;

/**
 * Erros do advice no formato publicado no {@code openapi.json} (SPEC-007, seção 7.7; CA-12). O
 * MockMvc roda sem os filtros de segurança para chegar aos handlers; 401 e 403 são verificados pelo
 * {@code ApiAuthorizationMatrixTest}. 404, 409, 422 e 500 vêm de um controller que só existe aqui,
 * porque as rotas de exemplo não produzem esses erros.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("test")
@WithoutDatabase
@Import(ApiErrorHandlingTest.ErrorProbe.class)
class ApiErrorHandlingTest {

  @Autowired private WebApplicationContext context;

  /** Mock de {@code WithoutDatabase}: o preset válido chega ao caso de uso da T12. */
  @Autowired private UserDirectory users;

  /** Mocks de {@code WithoutDatabase}: o pedido de relatório válido chega ao caso de uso da T27. */
  @Autowired private SessionStore sessions;

  @Autowired private ParticipationStore participations;

  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    mvc = MockMvcBuilders.webAppContextSetup(context).build();
  }

  @Test
  void reportsBeanValidationErrorsWithTheJsonFieldNames() throws Exception {
    var problem = problem(postJson("/api/v1/sessions", "{\"description\":\"x\"}"), 400);

    assertThat(errors(problem))
        .containsExactlyInAnyOrder(
            Map.of("field", "title", "message", "não deve estar em branco"),
            Map.of("field", "class_group", "message", "não deve estar em branco"),
            Map.of("field", "deadline", "message", "não deve ser nulo"),
            Map.of("field", "preset_id", "message", "não deve ser nulo"));
  }

  @Test
  void reportsNestedAndIndexedFields() throws Exception {
    var enrollment =
        ExampleRequests.body("POST /api/v1/enrollments")
            .replace("\"programs\":[]", "\"programs\":[{\"name\":\"\"}]");
    var problem = problem(postJson("/api/v1/enrollments", enrollment), 400);

    assertThat(fields(problem)).containsExactly("initial_state.programs[0].name");
  }

  @Test
  void keepsMessagesInPortugueseWhateverTheAcceptLanguage() throws Exception {
    var request =
        post("/api/v1/sessions/" + ExampleValues.SESSION_ID + "/reports")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept-Language", "en-US")
            .content("{}");
    var problem = problem(request, 400);

    assertThat(errors(problem))
        .containsExactly(Map.of("field", "type", "message", "não deve ser nulo"));
  }

  @Test
  void reportsCrossFieldRulesOnTheFieldToFix() throws Exception {
    var report =
        problem(
            postJson(
                "/api/v1/sessions/" + ExampleValues.SESSION_ID + "/reports",
                "{\"type\":\"individual\"}"),
            400);
    var general =
        problem(
            postJson(
                "/api/v1/sessions/" + ExampleValues.SESSION_ID + "/reports",
                "{\"type\":\"general\",\"participation_id\":\""
                    + ExampleValues.PARTICIPATION_ID
                    + "\"}"),
            400);
    var preset =
        problem(
            postJson(
                "/api/v1/presets",
                "{\"name\":\"P\",\"items\":[{\"catalog_item_id\":\""
                    + ExampleValues.CATALOG_ITEM_ID
                    + "\"},{}]}"),
            400);
    var events =
        problem(
            postJson(
                ExampleRequests.path("/api/v1/connections/{id}/events"),
                ExampleRequests.body("POST /api/v1/connections/{id}/events")
                    .replace(
                        "\"data\":{}",
                        "\"data\":{},\"evidence_id\":\"" + ExampleValues.EVIDENCE_ID + "\"")),
            400);

    assertThat(errors(report))
        .containsExactly(
            Map.of(
                "field", "participation_id", "message", "é obrigatório no relatório individual"));
    assertThat(errors(general))
        .containsExactly(
            Map.of("field", "participation_id", "message", "não se aplica ao relatório geral"));
    assertThat(errors(preset))
        .containsExactly(
            Map.of(
                "field",
                "items[1]",
                "message",
                "informe exatamente um entre catalog_item_id e free_item"));
    assertThat(errors(events))
        .containsExactly(
            Map.of(
                "field",
                "events[0].evidence_sha256",
                "message",
                "é obrigatório quando evidence_id é informado"));
  }

  @Test
  void acceptsTheValidBodiesOfTheCrossFieldRules() throws Exception {
    var individual =
        "{\"type\":\"individual\",\"participation_id\":\"" + ExampleValues.PARTICIPATION_ID + "\"}";
    var freeItem =
        "{\"name\":\"P\",\"items\":[{\"free_item\":{\"type\":\"domain_url\",\"value\":\"a.invalid\"}}]}";

    ExampleSessions.stub(sessions, users);
    ExampleParticipations.stub(participations, sessions, users);
    when(users.registerCurrentUser())
        .thenReturn(
            Optional.of(new UserSummary(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME)));

    assertThat(
            status(
                postJson("/api/v1/sessions/" + ExampleValues.SESSION_ID + "/reports", individual)))
        .isEqualTo(202);

    assertThat(status(postJson("/api/v1/presets", freeItem))).isEqualTo(201);
  }

  @Test
  void validatesQueryAndPathParameters() throws Exception {
    assertThat(errors(problem(get("/api/v1/sessions?size=500"), 400)))
        .containsExactly(Map.of("field", "size", "message", "deve ser menor que ou igual à 200"));
    assertThat(fields(problem(get("/api/v1/sessions?status=desconhecido"), 400)))
        .containsExactly("status");
    assertThat(fields(problem(get("/api/v1/sessions/nao-e-uuid"), 400))).containsExactly("id");
    assertThat(
            fields(
                problem(get("/api/v1/coordination/sessions?class_group=" + "A".repeat(101)), 400)))
        .containsExactly("class_group");
    assertThat(
            fields(
                problem(
                    get(
                        "/api/v1/sessions/"
                            + ExampleValues.SESSION_ID
                            + "/events?participation_id=x"),
                    400)))
        .containsExactly("participation_id");
  }

  @Test
  void reportsUnreadableBodies() throws Exception {
    var malformed = problem(postJson("/api/v1/sessions", "{"), 400);
    var wrongType =
        problem(
            patch("/api/v1/sessions/" + ExampleValues.SESSION_ID + "/deadline")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"deadline\":\"amanha\"}"),
            400);

    assertThat(malformed.path("detail").asString())
        .isEqualTo("O corpo da requisição está ausente ou não é um JSON válido.");
    assertThat(errors(malformed)).isEmpty();
    assertThat(errors(wrongType))
        .containsExactly(Map.of("field", "deadline", "message", "valor inválido"));
  }

  @Test
  void formatsTheErrorsOfTheOwnerTasks() throws Exception {
    var notFound = problem(get("/error-probe/not-found"), 404);
    var conflict = problem(get("/error-probe/conflict"), 409);
    var unprocessable = problem(get("/error-probe/unprocessable"), 422);

    assertThat(notFound.path("detail").asString())
        .isEqualTo("O recurso não existe ou não está visível para o usuário.");
    assertThat(conflict.path("detail").asString()).isEqualTo("A sessão já foi iniciada.");
    assertThat(errors(unprocessable))
        .containsExactly(Map.of("field", "preset_id", "message", "preset inexistente"));
    assertThat(errors(problem(get("/error-probe/unprocessable-without-errors"), 422))).isEmpty();
  }

  @Test
  void hidesTheDetailsOfUnexpectedErrors() throws Exception {
    var result = mvc.perform(get("/error-probe/unexpected")).andReturn();
    var body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);

    assertThat(result.getResponse().getStatus()).isEqualTo(500);
    assertThat(result.getResponse().getContentType()).isEqualTo("application/problem+json");
    var problem = ApiHttpTest.json(body);
    assertThat(problem.path("type").asString()).isEqualTo("urn:argos:problem:internal-error");
    assertThat(problem.path("title").asString()).isEqualTo("Erro interno");
    assertThat(problem.path("instance").asString()).isEqualTo("/error-probe/unexpected");
    assertThat(body).doesNotContain("segredo").doesNotContain("IllegalStateException");
  }

  @Test
  void keepsOtherSpringErrorsInProblemDetail() throws Exception {
    var result =
        mvc.perform(post("/api/v1/sessions").contentType(MediaType.TEXT_PLAIN).content("texto"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(415);
    assertThat(result.getResponse().getContentType()).isEqualTo("application/problem+json");
    assertThat(
            ApiHttpTest.json(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("instance")
                .asString())
        .isEqualTo("/api/v1/sessions");
  }

  private static RequestBuilder postJson(String path, String body) {
    return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
  }

  private int status(RequestBuilder request) throws Exception {
    return mvc.perform(request).andReturn().getResponse().getStatus();
  }

  /**
   * Executa, confere status e tipo de mídia, e compara {@code type}, {@code title} e {@code status}
   * com o exemplo publicado no {@code openapi.json} para o mesmo status.
   */
  private JsonNode problem(RequestBuilder request, int status) throws Exception {
    MvcResult result = mvc.perform(request).andReturn();
    var response = result.getResponse();
    assertThat(response.getStatus()).isEqualTo(status);
    assertThat(response.getContentType()).isEqualTo("application/problem+json");
    var problem = ApiHttpTest.json(response.getContentAsString(StandardCharsets.UTF_8));
    var example = publishedExample(status);
    assertThat(problem.path("type")).isEqualTo(example.path("type"));
    assertThat(problem.path("title")).isEqualTo(example.path("title"));
    assertThat(problem.path("status")).isEqualTo(example.path("status"));
    assertThat(problem.path("instance").asString()).isEqualTo(result.getRequest().getRequestURI());
    assertThat(problem.has("errors")).isEqualTo(status == 400 || status == 422);
    if (status == 400 && !errors(problem).isEmpty()) {
      assertThat(problem.path("detail")).isEqualTo(example.path("detail"));
    }
    return problem;
  }

  private static JsonNode publishedExample(int status) {
    for (var path : ApiHttpTest.savedDocument().path("paths").properties()) {
      for (var operation : path.getValue().properties()) {
        var example =
            operation
                .getValue()
                .path("responses")
                .path(String.valueOf(status))
                .path("content")
                .path("application/problem+json")
                .path("example");
        if (example.isObject()) {
          return example;
        }
      }
    }
    throw new AssertionError("Nenhum exemplo publicado para " + status);
  }

  private static List<Map<String, String>> errors(JsonNode problem) {
    return problem
        .path("errors")
        .valueStream()
        .map(
            error ->
                Map.of(
                    "field",
                    error.path("field").asString(),
                    "message",
                    error.path("message").asString()))
        .toList();
  }

  private static List<String> fields(JsonNode problem) {
    return errors(problem).stream().map(error -> error.get("field")).toList();
  }

  /** Simula as exceções que as tarefas donas vão lançar (SPEC-007, seção 7.7). */
  @RestController
  static class ErrorProbe {

    @GetMapping("/error-probe/not-found")
    String notFound() {
      throw new ErrorResponseException(HttpStatus.NOT_FOUND);
    }

    @GetMapping("/error-probe/conflict")
    String conflict() {
      throw new ErrorResponseException(
          HttpStatus.CONFLICT,
          ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "A sessão já foi iniciada."),
          null);
    }

    @GetMapping("/error-probe/unprocessable")
    String unprocessable() {
      var problem = ProblemDetail.forStatus(HttpStatus.UNPROCESSABLE_CONTENT);
      problem.setProperty(
          "errors", List.of(Map.of("field", "preset_id", "message", "preset inexistente")));
      throw new ErrorResponseException(HttpStatus.UNPROCESSABLE_CONTENT, problem, null);
    }

    @GetMapping("/error-probe/unprocessable-without-errors")
    String unprocessableWithoutErrors() {
      throw new ErrorResponseException(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @GetMapping("/error-probe/unexpected")
    String unexpected() {
      throw new IllegalStateException("segredo interno");
    }
  }
}
