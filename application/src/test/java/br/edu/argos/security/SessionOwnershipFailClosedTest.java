package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import br.edu.argos.security.ApiAuthorizationMatrixTest.Caller;
import br.edu.argos.security.ApiAuthorizationMatrixTest.Rule;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.ExampleRequests;
import java.util.ArrayList;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

/**
 * Sem a {@link SessionOwnerLookup} do tipo de recurso, as rotas que dependem dele negam o acesso a
 * todos, inclusive ao coordenador (SPEC-007, seção 7.6; CA-09). A sessão tem implementação desde a
 * T13 (SPEC-011), a participação desde a T14 (SPEC-013), o evento desde a T21 (SPEC-018) e o
 * relatório desde a T27 (SPEC-022); a evidência continua fechada até a T23.
 */
class SessionOwnershipFailClosedTest extends ApiHttpTest {

  @Autowired private ApplicationContext context;

  @Test
  void runsOnlyWithTheSessionParticipationEventAndReportLookups() {
    assertThat(context.getBeansOfType(SessionOwnerLookup.class).values())
        .extracting(SessionOwnerLookup::resource)
        .containsExactlyInAnyOrder(
            SessionResource.SESSION,
            SessionResource.PARTICIPATION,
            SessionResource.EVENT,
            SessionResource.REPORT);
  }

  @TestFactory
  Stream<DynamicTest> deniesEveryRouteWhoseResourceHasNoLookup() {
    var operations =
        ApiAuthorizationMatrixTest.operationsWith(Rule.SESSION_READ, Rule.SESSION_CONDUCT).stream()
            .filter(operation -> !operation.contains(" /api/v1/sessions/{id}"))
            .filter(operation -> !operation.contains(" /api/v1/participations/{id}"))
            .filter(operation -> !operation.contains(" /api/v1/events/{id}"))
            .filter(operation -> !operation.contains(" /api/v1/reports/{id}"))
            .toList();
    assertThat(operations).hasSize(1);
    var tests = new ArrayList<DynamicTest>();
    for (var operation : operations) {
      for (var caller : new Caller[] {Caller.PROFESSOR_A, Caller.COORDINATOR}) {
        tests.add(
            DynamicTest.dynamicTest(
                caller + " · " + operation,
                () -> {
                  var parts = operation.split(" ", 2);
                  var response =
                      send(
                          parts[0],
                          ExampleRequests.path(parts[1]),
                          ApiAuthorizationMatrixTest.token(caller),
                          ExampleRequests.body(operation));
                  assertThat(response.statusCode()).isEqualTo(403);
                  assertThat(response.body()).contains("urn:argos:problem:forbidden");
                }));
      }
    }
    return tests.stream();
  }
}
