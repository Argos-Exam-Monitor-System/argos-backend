package br.edu.argos.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.ArgosApplication;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

class ApplicationModulesTest {

  @Test
  void verifiesBusinessModulesAndTheirBoundaries() {
    var modules = ApplicationModules.of(ArgosApplication.class);

    assertThat(modules.stream().map(module -> module.getIdentifier().toString()))
        .containsExactlyInAnyOrder(
            "auth",
            "sessions",
            "presets",
            "participation",
            "monitoring",
            "evidence",
            "realtime",
            "audit",
            "reports");
    modules.forEach(module -> assertThat(module.getNamedInterfaces().getByName("api")).isPresent());

    modules.verify();
  }

  @Test
  void keepsTheAuthorizedDependencyMatrixRestrictedToPublicApis() throws Exception {
    var allowedDependencies =
        Map.of(
            "audit",
                Set.of("auth :: api", "sessions :: api", "participation :: api", "reports :: api"),
            "auth", Set.<String>of(),
            "sessions", Set.of("auth :: api", "presets :: api"),
            "presets", Set.of("auth :: api"),
            "participation", Set.of("auth :: api", "sessions :: api"),
            "monitoring", Set.of("sessions :: api", "participation :: api"),
            "evidence", Set.of("monitoring :: api", "auth :: api"),
            "reports",
                Set.of(
                    "auth :: api",
                    "sessions :: api",
                    "participation :: api",
                    "monitoring :: api",
                    "evidence :: api"),
            "realtime",
                Set.of(
                    "auth :: api",
                    "sessions :: api",
                    "participation :: api",
                    "monitoring :: api",
                    "evidence :: api",
                    "reports :: api"));

    for (var entry : allowedDependencies.entrySet()) {
      var modulePackage =
          Class.forName("br.edu.argos." + entry.getKey() + ".package-info").getPackage();
      var declaration = modulePackage.getAnnotation(ApplicationModule.class);

      assertThat(declaration).isNotNull();
      assertThat(declaration.type()).isEqualTo(ApplicationModule.Type.CLOSED);
      assertThat(declaration.allowedDependencies())
          .containsExactlyInAnyOrderElementsOf(entry.getValue());
    }
  }
}
