package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.auth.api.SessionOwnerLookup;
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
 * Sem nenhuma {@link SessionOwnerLookup}, que é o estado em produção até a T13, as rotas de sessão
 * negam o acesso a todos, inclusive ao coordenador (SPEC-007, seção 7.6; CA-09).
 */
class SessionOwnershipFailClosedTest extends ApiHttpTest {

  @Autowired private ApplicationContext context;

  @Test
  void runsWithoutAnySessionOwnerLookup() {
    assertThat(context.getBeansOfType(SessionOwnerLookup.class)).isEmpty();
  }

  @TestFactory
  Stream<DynamicTest> deniesEverySessionRouteToEveryone() {
    var operations =
        ApiAuthorizationMatrixTest.operationsWith(Rule.SESSION_READ, Rule.SESSION_CONDUCT);
    assertThat(operations).hasSize(18);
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
