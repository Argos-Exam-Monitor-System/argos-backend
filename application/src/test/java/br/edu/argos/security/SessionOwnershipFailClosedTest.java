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
 * todos, inclusive ao coordenador (SPEC-007, seção 7.6; CA-09). Desde a T13 só a sessão tem
 * implementação (SPEC-011); participação, evento, relatório e evidência continuam fechados até a
 * T14, a T21, a T27 e a T23.
 */
class SessionOwnershipFailClosedTest extends ApiHttpTest {

  @Autowired private ApplicationContext context;

  @Test
  void runsOnlyWithTheSessionLookup() {
    assertThat(context.getBeansOfType(SessionOwnerLookup.class).values())
        .extracting(SessionOwnerLookup::resource)
        .containsExactly(SessionResource.SESSION);
  }

  @TestFactory
  Stream<DynamicTest> deniesEveryRouteWhoseResourceHasNoLookup() {
    var operations =
        ApiAuthorizationMatrixTest.operationsWith(Rule.SESSION_READ, Rule.SESSION_CONDUCT).stream()
            .filter(operation -> !operation.contains(" /api/v1/sessions/{id}"))
            .toList();
    assertThat(operations).hasSize(7);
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
