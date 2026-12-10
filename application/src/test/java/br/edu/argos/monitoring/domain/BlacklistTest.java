package br.edu.argos.monitoring.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Reaplicação da blacklist (RF-39; SPEC-015, seção 7.10, P-03 e Q-08). Itens sintéticos. */
class BlacklistTest {

  private static final String ITEMS =
      """
      [{"id":"c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7f8","name":"Programa de IA Exemplo",
        "category":"program","rules":{"process_names":["iaexemplo.exe"],
        "original_names":["IAExemploSetup.exe"],"signers":["Exemplo Ltda"],
        "command_line_contains":["--modo-ia"]}},
       {"id":"c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7f9","name":"Site de IA Exemplo",
        "category":"site","rules":{"domains":["ia.example"],
        "urls":["https://busca.example/ia"]}},
       {"id":"c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7fa","name":"Extensão Exemplo",
        "category":"extension","rules":{"extension_ids":["abcdefghijklmnop"]}},
       {"id":"c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7fb","name":"Termo de IA Exemplo",
        "category":"site","rules":{"urls":["/Termo-IA"]}},
       {"id":"ca7a1060-0000-4000-8000-000000000401","name":"Janela oculta da captura",
        "category":"general_signal","rules":{}}]
      """;

  private final Blacklist blacklist = Blacklist.parse(ITEMS);

  @ParameterizedTest
  @CsvSource({
    "process_started, name, IAEXEMPLO.EXE, Programa de IA Exemplo",
    "process_ended, original_name, iaexemplosetup.exe, Programa de IA Exemplo",
    "process_started, signer, Exemplo Ltda, Programa de IA Exemplo",
    "process_started, command_line, C:\\ia.exe --MODO-IA --x, Programa de IA Exemplo",
    "browser_url_changed, url, https://ia.example/chat, Site de IA Exemplo",
    "browser_url_changed, url, https://app.IA.example/, Site de IA Exemplo",
    "browser_url_changed, url, https://ia.example./chat, Site de IA Exemplo",
    "browser_url_changed, url, https://app.ia.example./, Site de IA Exemplo",
    "browser_url_changed, url, https://busca.example/ia?q=1, Site de IA Exemplo",
    "browser_url_changed, url, https://x.example/?p=https://busca.example/ia, Site de IA Exemplo",
    "browser_url_changed, url, https://qualquer.example/a/termo-ia/b, Termo de IA Exemplo",
    "browser_url_changed, url, https://qualquer.example/busca?q=/TERMO-IA, Termo de IA Exemplo",
    "browser_extension_detected, extension_id, ABCDEFGHIJKLMNOP, Extensão Exemplo",
    "vscode_extension_detected, extension_id, abcdefghijklmnop, Extensão Exemplo"
  })
  void matchingDataIsAnAlertWithTheItemName(String type, String field, String value, String item) {
    var result = blacklist.classify(type, Map.of(field, value));

    assertThat(result.classification()).isEqualTo(EventClassification.ALERT);
    assertThat(result.itemName()).isEqualTo(item);
  }

  @ParameterizedTest
  @CsvSource({
    "process_started, name, editor.exe",
    "process_started, signer, exemplo ltda",
    "browser_url_changed, url, https://naoia.example/",
    "browser_url_changed, url, https://busca.example/outra",
    "browser_url_changed, url, https://qualquer.example/a/termo",
    "browser_extension_detected, extension_id, zzzzzzzzzzzzzzzz",
    "window_focus_changed, title, iaexemplo.exe",
    "process_started, other, iaexemplo.exe"
  })
  void dataWithoutAMatchIsARecord(String type, String field, String value) {
    var result = blacklist.classify(type, Map.of(field, value));

    assertThat(result.classification()).isEqualTo(EventClassification.RECORD);
    assertThat(result.itemName()).isNull();
  }

  @Test
  void domainRuleWrittenWithAFinalDotMatchesTheDomainWithoutIt() {
    var withDot =
        Blacklist.parse(
            """
            [{"id":"c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7fc","name":"Com ponto",
              "category":"site","rules":{"domains":["exemplo.example."]}},
             {"id":"c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7fd","name":"Só ponto",
              "category":"site","rules":{"domains":["."]}}]
            """);

    assertThat(
            withDot.classify("browser_url_changed", Map.of("url", "https://app.exemplo.example/x")))
        .isEqualTo(new Blacklist.ServerClassification(EventClassification.ALERT, "Com ponto"));
    assertThat(
            withDot
                .classify("browser_url_changed", Map.of("url", "https://outro.example/"))
                .classification())
        .isEqualTo(EventClassification.RECORD);
  }

  @Test
  void emptyUrlTermMatchesNothing() {
    var withEmptyTerm =
        Blacklist.parse(
            """
            [{"id":"c1a2b3c4-d5e6-4f70-8192-a3b4c5d6e7fc","name":"Termo vazio",
              "category":"site","rules":{"urls":[""]}}]
            """);

    var result =
        withEmptyTerm.classify("browser_url_changed", Map.of("url", "https://qualquer.example/"));

    assertThat(result.classification()).isEqualTo(EventClassification.RECORD);
    assertThat(result.itemName()).isNull();
  }

  @Test
  void generalSignalIsAlwaysAnAlert() {
    assertThat(blacklist.classify("window_hidden_from_capture", Map.of()))
        .isEqualTo(
            new Blacklist.ServerClassification(
                EventClassification.ALERT, "Janela oculta da captura"));
    assertThat(blacklist.classify("debugger_attached", Map.of()).classification())
        .isEqualTo(EventClassification.ALERT);
    assertThat(Blacklist.parse("[]").classify("clock_changed", Map.of()).classification())
        .isEqualTo(EventClassification.ALERT);
  }

  @Test
  void rejectsItemsThatAreNotAList() {
    assertThatThrownBy(() -> Blacklist.parse("{}")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Blacklist.parse("[")).isInstanceOf(IllegalArgumentException.class);
  }
}
