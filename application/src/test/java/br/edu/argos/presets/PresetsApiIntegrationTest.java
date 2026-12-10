package br.edu.argos.presets;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestDatabase;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;

/**
 * Casos oficiais da T12 (SPEC-010, seção 9) com a aplicação completa: PostgreSQL 16.6 via
 * Testcontainers, V1 a V3 pelo Flyway, servidor HTTP real e tokens do emissor OIDC falso. Os dados
 * são sintéticos. Cada teste cria os próprios presets, então os testes não dependem da ordem.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class PresetsApiIntegrationTest {

  @Container static final TestDatabase POSTGRES = new TestDatabase();

  static final String CHATGPT_SITE = "ca7a1060-0000-4000-8000-000000000201";
  static final String CLAUDE_PROGRAM = "ca7a1060-0000-4000-8000-000000000102";
  static final String COPILOT_EXTENSION = "ca7a1060-0000-4000-8000-000000000301";
  static final String REMOTE_ACCESS_SIGNAL = "ca7a1060-0000-4000-8000-000000000402";
  static final String UNSUPPORTED_BROWSER_SIGNAL = "ca7a1060-0000-4000-8000-000000000414";
  static final String SYSTEM_PRESET_NO_AI = "ca7a1060-0000-4000-8000-000000000901";
  static final String SYSTEM_PRESET_NO_AI_NO_CHAT = "ca7a1060-0000-4000-8000-000000000902";

  /** Prefixo dos ids carregados pela V3; outros testes inserem itens com id aleatório. */
  static final String V3_ID_PREFIX = "ca7a1060-0000-4000-8000-%";

  static final String PROFESSOR_A_NAME = "Professor A";
  static final String PROFESSOR_B_NAME = "Professor B";
  static final String COORDINATOR_NAME = "Coordenador Teste";

  private static final AtomicInteger NEXT_REGISTRATION = new AtomicInteger(91_000_000);

  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-03T13:00:00Z");

  private static final String QUERY_CATEGORIES =
      """
      SELECT categoria::text AS categoria, count(*) AS total
      FROM catalogo_itens_blacklist WHERE id::text LIKE ? AND ativo
      GROUP BY categoria ORDER BY categoria::text
      """;

  private static final String QUERY_REMOVED =
      """
      SELECT count(*) FROM catalogo_itens_blacklist WHERE id::text IN (?, ?, ?, ?, ?, ?)
      """;

  private static final String QUERY_SYSTEM_PRESETS =
      """
      SELECT p.id::text AS id, p.nome AS nome, p.autor_tipo::text AS autor,
          p.autor_id AS autor_id, count(i.id) AS itens
      FROM presets_blacklist p LEFT JOIN itens_preset i ON i.preset_id = p.id
      WHERE p.id::text LIKE ?
      GROUP BY p.id, p.nome, p.autor_tipo, p.autor_id ORDER BY p.id::text
      """;

  private static final String QUERY_FREE_ITEMS =
      """
      SELECT count(*) FROM itens_preset
      WHERE preset_id::text LIKE ? AND catalogo_item_id IS NULL
      """;

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add(ApiHttpTest.EVENT_CONSUMER_STARTUP_PROPERTY, () -> "false");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  @Test
  @DisplayName("CT-008 — catálogo com programas, sites, extensões e sinais gerais")
  void ct008ConsultarCatalogo() throws Exception {
    var inactive = insertCatalogItem(false);

    var response = send("GET", "/api/v1/catalog", professorA(), null);

    assertThat(response.statusCode()).isEqualTo(200);
    var items = json(response);
    var categories = new ArrayList<String>();
    var ids = new ArrayList<String>();
    for (var item : items) {
      assertThat(item.has("id") && item.has("name") && item.has("category") && item.has("rules"))
          .isTrue();
      categories.add(item.path("category").asString());
      ids.add(item.path("id").asString());
    }
    assertThat(categories).contains("program", "site", "extension", "general_signal");
    // A ordem é programa, site, extensão e sinal geral (ordem do tipo do DER).
    assertThat(categories)
        .isSortedAccordingTo(
            (left, right) ->
                List.of("program", "site", "extension", "general_signal").indexOf(left)
                    - List.of("program", "site", "extension", "general_signal").indexOf(right));
    // Os 13 sinais do RN-19 e o navegador não suportado (PT-PD-12, 0412-catalogo).
    assertThat(categories.stream().filter("general_signal"::equals)).hasSize(14);
    assertThat(ids).doesNotContain(inactive.toString());

    var site = byId(items, CHATGPT_SITE);
    assertThat(texts(site.path("rules").path("domains"))).contains("chatgpt.com");
    var program = byId(items, CLAUDE_PROGRAM);
    assertThat(texts(program.path("rules").path("process_names"))).contains("claude.exe");
    assertThat(texts(program.path("rules").path("signers"))).isNotEmpty();
    assertThat(texts(program.path("rules").path("command_line_contains"))).isNotEmpty();
    var extension = byId(items, COPILOT_EXTENSION);
    assertThat(texts(extension.path("rules").path("extension_ids"))).contains("GitHub.copilot");
    var signal = byId(items, REMOTE_ACCESS_SIGNAL);
    assertThat(signal.path("name").asString()).isEqualTo("Acesso remoto");
    assertThat(texts(signal.path("rules").path("process_names")))
        .contains("AnyDesk.exe", "parsecd.exe", "vncviewer.exe");
    var browser = byId(items, UNSUPPORTED_BROWSER_SIGNAL);
    assertThat(browser.path("name").asString()).isEqualTo("Navegador não suportado");
    assertThat(texts(browser.path("rules").path("process_names")))
        .containsExactlyInAnyOrder("firefox.exe", "opera.exe");
    assertThat(texts(browser.path("rules").path("original_names"))).isNotEmpty();

    assertThat(send("GET", "/api/v1/catalog", coordinator(), null).statusCode()).isEqualTo(200);
  }

  @Test
  @DisplayName("A V3 carrega o catálogo e os presets do sistema decididos (0412-catalogo)")
  void v3CarregaOCatalogoEOsPresetsDoSistema() {
    var byCategory = jdbc.queryForList(QUERY_CATEGORIES, V3_ID_PREFIX);

    assertThat(byCategory)
        .extracting(row -> row.get("categoria") + "=" + row.get("total"))
        .containsExactlyInAnyOrder("programa=17", "site=16", "extensao=10", "sinal_geral=14");

    // Itens retirados por 0412-catalogo: Copilot CLI, Copilot web, Mistral e três do VS Code.
    assertThat(
            jdbc.queryForObject(
                QUERY_REMOVED,
                Integer.class,
                "ca7a1060-0000-4000-8000-000000000105",
                "ca7a1060-0000-4000-8000-000000000205",
                "ca7a1060-0000-4000-8000-000000000209",
                "ca7a1060-0000-4000-8000-000000000302",
                "ca7a1060-0000-4000-8000-000000000303",
                "ca7a1060-0000-4000-8000-000000000304"))
        .isZero();

    // Os dois presets do sistema, sem autor, com os itens de C1, C2 e C3 e também o C4.
    assertThat(jdbc.queryForList(QUERY_SYSTEM_PRESETS, V3_ID_PREFIX))
        .extracting(
            row ->
                row.get("id")
                    + "|"
                    + row.get("nome")
                    + "|"
                    + row.get("autor")
                    + "|"
                    + row.get("autor_id")
                    + "|"
                    + row.get("itens"))
        .containsExactly(
            SYSTEM_PRESET_NO_AI + "|Prova sem IA|sistema|null|31",
            SYSTEM_PRESET_NO_AI_NO_CHAT + "|Prova sem IA e sem comunicação|sistema|null|43");

    // Todo item dos presets do sistema é item de catálogo, nunca item livre.
    assertThat(jdbc.queryForObject(QUERY_FREE_ITEMS, Integer.class, V3_ID_PREFIX)).isZero();
  }

  @Test
  @DisplayName("CT-009 — preset com itens do catálogo, um programa .exe e um domínio")
  void ct009CriarPresetComItensDoCatalogoELivres() throws Exception {
    var response =
        send(
            "POST",
            "/api/v1/presets",
            professorA(),
            presetBody(
                "Programação sem IA",
                catalogItem(CHATGPT_SITE),
                catalogItem(CLAUDE_PROGRAM),
                freeItem("program", "iaexemplo.exe"),
                freeItem("domain_url", "ia.exemplo.invalid"),
                freeItem("domain_url", "https://outra.exemplo.invalid/chat")));

    assertThat(response.statusCode()).isEqualTo(201);
    var preset = json(response);
    var id = preset.path("id").asString();
    assertThat(response.headers().firstValue("Location")).hasValue("/api/v1/presets/" + id);
    assertThat(preset.path("name").asString()).isEqualTo("Programação sem IA");
    assertThat(preset.path("author_type").asString()).isEqualTo("teacher");
    assertThat(preset.path("author").path("name").asString()).isEqualTo(PROFESSOR_A_NAME);
    assertThat(preset.path("author").path("id").asString())
        .isEqualTo(
            registered(TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, PROFESSOR_A_NAME)
                .toString());
    assertThat(preset.has("origin_preset_id")).isFalse();
    assertThat(preset.has("updated_at")).isFalse();
    assertThat(preset.path("items")).hasSize(5);
    assertThat(itemSummaries(preset))
        .containsExactly(
            "catalog:" + CLAUDE_PROGRAM,
            "catalog:" + CHATGPT_SITE,
            "program:iaexemplo.exe",
            "domain_url:https://outra.exemplo.invalid/chat",
            "domain_url:ia.exemplo.invalid");

    var stored = json(send("GET", "/api/v1/presets/" + id, professorA(), null));
    assertThat(stored).isEqualTo(preset);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM itens_preset WHERE preset_id = ?::uuid", Integer.class, id))
        .isEqualTo(5);
    assertThat(
            jdbc.queryForList(
                """
                SELECT tipo_item_livre::text || ':' || valor_livre FROM itens_preset
                WHERE preset_id = ?::uuid AND catalogo_item_id IS NULL ORDER BY 1
                """,
                String.class,
                id))
        .containsExactly(
            "dominio_url:https://outra.exemplo.invalid/chat",
            "dominio_url:ia.exemplo.invalid",
            "programa:iaexemplo.exe");
  }

  @Test
  @DisplayName("CT-009 — item de catálogo inexistente ou inativo e item livre inválido")
  void ct009RecusaItensInvalidos() throws Exception {
    var before = presetCount();
    var unknown =
        send(
            "POST",
            "/api/v1/presets",
            professorA(),
            presetBody(
                "Preset inválido",
                catalogItem(CHATGPT_SITE),
                catalogItem(UUID.randomUUID().toString()),
                catalogItem(insertCatalogItem(false).toString())));
    var invalidProgram =
        send(
            "POST",
            "/api/v1/presets",
            professorA(),
            presetBody("Preset inválido", freeItem("program", "C:\\\\Temp\\\\ia.exe")));
    var invalidDomain =
        send(
            "POST",
            "/api/v1/presets",
            professorA(),
            presetBody("Preset inválido", freeItem("domain_url", "ftp://ia.exemplo.invalid")));

    assertThat(unknown.statusCode()).isEqualTo(422);
    assertThat(errors(json(unknown)))
        .containsExactly(
            Map.of(
                "field", "items[1].catalog_item_id",
                "message", "item de catálogo inexistente ou inativo"),
            Map.of(
                "field", "items[2].catalog_item_id",
                "message", "item de catálogo inexistente ou inativo"));
    assertThat(invalidProgram.statusCode()).isEqualTo(400);
    assertThat(errors(json(invalidProgram)))
        .containsExactly(
            Map.of(
                "field", "items[0].free_item.value",
                "message", "informe o nome de um programa .exe, sem caminho"));
    assertThat(invalidDomain.statusCode()).isEqualTo(400);
    assertThat(errors(json(invalidDomain)))
        .containsExactly(
            Map.of(
                "field", "items[0].free_item.value",
                "message", "informe um domínio ou uma URL http ou https"));
    assertThat(presetCount()).isEqualTo(before);
  }

  @Test
  @DisplayName("CT-010 — professor B usa o preset do professor A, com o autor exibido")
  void ct010UsarPresetDeOutroProfessor() throws Exception {
    var presetA = createPreset(professorA(), "Preset do professor A", catalogItem(CHATGPT_SITE));

    var list = listed(professorB(), "q=" + encode("Preset do professor A"));
    var single = send("GET", "/api/v1/presets/" + presetA, professorB(), null);

    var listed = byId(list, presetA);
    assertThat(listed.path("author").path("name").asString()).isEqualTo(PROFESSOR_A_NAME);
    assertThat(listed.path("owned").asBoolean()).isFalse();
    assertThat(single.statusCode()).isEqualTo(200);
    assertThat(json(single)).isEqualTo(listed);
    assertThat(send("GET", "/api/v1/presets/" + presetA, coordinator(), null).statusCode())
        .isEqualTo(200);
  }

  @Test
  @DisplayName("CT-011 e TRN-20 — editar o preset de outro autor cria uma cópia")
  void ct011EditarPresetDeOutroAutor() throws Exception {
    var presetA = createPreset(professorA(), "Original de A", catalogItem(CHATGPT_SITE));
    var originalA = json(send("GET", "/api/v1/presets/" + presetA, professorB(), null));
    var originalRow = presetRow(presetA);

    var edit =
        send(
            "PUT",
            "/api/v1/presets/" + presetA,
            professorB(),
            presetBody("Versão de B", catalogItem(CLAUDE_PROGRAM), freeItem("program", "b.exe")));

    assertThat(edit.statusCode()).isEqualTo(201);
    var copy = json(edit);
    var copyId = copy.path("id").asString();
    assertThat(copyId).isNotEqualTo(presetA);
    assertThat(edit.headers().firstValue("Location")).hasValue("/api/v1/presets/" + copyId);
    assertThat(copy.path("origin_preset_id").asString()).isEqualTo(presetA);
    assertThat(copy.path("author").path("name").asString()).isEqualTo(PROFESSOR_B_NAME);
    assertThat(copy.path("name").asString()).isEqualTo("Versão de B");
    assertThat(itemSummaries(copy)).containsExactly("catalog:" + CLAUDE_PROGRAM, "program:b.exe");
    // O original de A não muda: mesmo corpo, mesma linha e os mesmos itens.
    assertThat(json(send("GET", "/api/v1/presets/" + presetA, professorB(), null)))
        .isEqualTo(originalA);
    assertThat(presetRow(presetA)).isEqualTo(originalRow);
    assertThat(
            jdbc.queryForObject(
                "SELECT origem_preset_id FROM presets_blacklist WHERE id = ?::uuid",
                UUID.class,
                copyId))
        .isEqualTo(UUID.fromString(presetA));

    // A cópia é de B: B a altera no mesmo registro.
    var own =
        send(
            "PUT",
            "/api/v1/presets/" + copyId,
            professorB(),
            presetBody("Versão de B revista", freeItem("domain_url", "b.exemplo.invalid")));
    assertThat(own.statusCode()).isEqualTo(200);
    assertThat(json(own).path("id").asString()).isEqualTo(copyId);
    assertThat(json(own).path("origin_preset_id").asString()).isEqualTo(presetA);
    assertThat(json(own).has("updated_at")).isTrue();
    assertThat(itemSummaries(json(own))).containsExactly("domain_url:b.exemplo.invalid");

    // O coordenador também é outro autor: recebe uma cópia.
    var byCoordinator =
        send("PUT", "/api/v1/presets/" + presetA, coordinator(), presetBody("Do coordenador"));
    assertThat(byCoordinator.statusCode()).isEqualTo(201);
    assertThat(json(byCoordinator).path("author").path("name").asString())
        .isEqualTo(COORDINATOR_NAME);
    assertThat(json(byCoordinator).path("author_type").asString()).isEqualTo("teacher");
  }

  @Test
  @DisplayName("TRN-20 — copiar um preset mantém os itens e registra a origem")
  void trn20CopiarPreset() throws Exception {
    var presetA =
        createPreset(
            professorA(),
            "Preset compartilhado",
            catalogItem(CHATGPT_SITE),
            freeItem("program", "copia.exe"));
    var original = json(send("GET", "/api/v1/presets/" + presetA, professorA(), null));

    var response = send("POST", "/api/v1/presets/" + presetA + "/copy", professorB(), null);

    assertThat(response.statusCode()).isEqualTo(201);
    var copy = json(response);
    assertThat(copy.path("name").asString()).isEqualTo("Preset compartilhado (cópia)");
    assertThat(copy.path("origin_preset_id").asString()).isEqualTo(presetA);
    assertThat(copy.path("author").path("name").asString()).isEqualTo(PROFESSOR_B_NAME);
    assertThat(itemSummaries(copy)).isEqualTo(itemSummaries(original));
    assertThat(itemIds(copy)).doesNotContainAnyElementsOf(itemIds(original));
    assertThat(json(send("GET", "/api/v1/presets/" + presetA, professorA(), null)))
        .isEqualTo(original);
    assertThat(
            send("POST", "/api/v1/presets/" + UUID.randomUUID() + "/copy", professorB(), null)
                .statusCode())
        .isEqualTo(404);
  }

  @Test
  @DisplayName("CT-075 (API) — cópia do preset de outro autor pronta para a sessão de B")
  void ct075EditarPresetDeOutroAutorNaCriacaoDaSessao() throws Exception {
    var presetA = createPreset(professorA(), "Preset de A para a prova", catalogItem(CHATGPT_SITE));
    var originalRow = presetRow(presetA);

    var edit =
        send(
            "PUT",
            "/api/v1/presets/" + presetA,
            professorB(),
            presetBody(
                "Preset de B para a prova",
                catalogItem(CHATGPT_SITE),
                freeItem("program", "x.exe")));
    var copyId = UUID.fromString(json(edit).path("id").asString());

    assertThat(edit.statusCode()).isEqualTo(201);
    assertThat(ids(listed(professorB(), "q=" + encode("para a prova"))))
        .contains(copyId.toString(), presetA);
    // O vínculo com a sessão é da T13 (POST /sessions); aqui a cópia é aceita como preset dela.
    var session =
        insertSession(
            registered(TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, PROFESSOR_B_NAME),
            copyId,
            "criada");
    assertThat(
            jdbc.queryForObject(
                "SELECT preset_id FROM sessoes_avaliacao WHERE id = ?", UUID.class, session))
        .isEqualTo(copyId);
    assertThat(presetRow(presetA)).isEqualTo(originalRow);
  }

  @Test
  @DisplayName("CT-076 (API) — preset criado na criação da sessão, com o professor como autor")
  void ct076CriarPresetNaCriacaoDaSessao() throws Exception {
    var response =
        send(
            "POST",
            "/api/v1/presets",
            professorB(),
            presetBody("Criado na tela da sessão", freeItem("domain_url", "ia.exemplo.invalid")));

    assertThat(response.statusCode()).isEqualTo(201);
    var preset = json(response);
    var id = UUID.fromString(preset.path("id").asString());
    assertThat(preset.path("author").path("id").asString())
        .isEqualTo(
            registered(TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, PROFESSOR_B_NAME)
                .toString());
    assertThat(
            jdbc.queryForObject(
                "SELECT autor_tipo::text FROM presets_blacklist WHERE id = ?", String.class, id))
        .isEqualTo("professor");
    // O vínculo com a sessão é da T13 (POST /sessions); aqui o preset é aceito como preset dela.
    var session =
        insertSession(
            registered(TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, PROFESSOR_B_NAME),
            id,
            "criada");
    assertThat(
            jdbc.queryForObject(
                "SELECT preset_id FROM sessoes_avaliacao WHERE id = ?", UUID.class, session))
        .isEqualTo(id);
  }

  @Test
  @DisplayName("DER-010 — item do catálogo ou valor livre, exatamente um")
  void der010ItemDoCatalogoOuValorLivre() throws Exception {
    var neither = send("POST", "/api/v1/presets", professorA(), presetBody("DER-010", "{}"));
    var both =
        send(
            "POST",
            "/api/v1/presets",
            professorA(),
            presetBody(
                "DER-010",
                "{\"catalog_item_id\":\""
                    + CHATGPT_SITE
                    + "\",\"free_item\":{\"type\":\"program\",\"value\":\"a.exe\"}}"));
    var id =
        createPreset(
            professorA(),
            "DER-010 válido",
            catalogItem(CHATGPT_SITE),
            freeItem("program", "valido.exe"));

    for (var response : List.of(neither, both)) {
      assertThat(response.statusCode()).isEqualTo(400);
      assertThat(errors(json(response)))
          .containsExactly(
              Map.of(
                  "field", "items[0]",
                  "message", "informe exatamente um entre catalog_item_id e free_item"));
    }
    assertThat(
            jdbc.queryForList(
                """
                SELECT (catalogo_item_id IS NOT NULL)::text || ':'
                    || (tipo_item_livre IS NOT NULL AND valor_livre IS NOT NULL)::text
                FROM itens_preset WHERE preset_id = ?::uuid ORDER BY 1
                """,
                String.class,
                id))
        .containsExactly("false:true", "true:false");
  }

  @Test
  @DisplayName("CT-109 — o autor edita o preset usado na sessão em andamento de B (PD-08)")
  void ct109PresetEmUsoEditadoPeloAutor() throws Exception {
    var presetA = createPreset(professorA(), "Preset em uso", catalogItem(CHATGPT_SITE));
    var session =
        insertSession(
            registered(TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, PROFESSOR_B_NAME),
            UUID.fromString(presetA),
            "em_andamento");
    var snapshot = "{\"items\":[{\"name\":\"ChatGPT\",\"domains\":[\"chatgpt.com\"]}]}";
    insertBlacklistVersion(session, 1, snapshot);

    var edit =
        send(
            "PUT",
            "/api/v1/presets/" + presetA,
            professorA(),
            presetBody("Preset em uso, editado", freeItem("program", "novo.exe")));

    assertThat(edit.statusCode()).isEqualTo(200);
    assertThat(json(edit).path("id").asString()).isEqualTo(presetA);
    assertThat(itemSummaries(json(edit))).containsExactly("program:novo.exe");
    // A sessão mantém o vínculo, a versão e a cópia das regras feita na criação.
    assertThat(
            jdbc.queryForMap(
                "SELECT preset_id, blacklist_versao_atual FROM sessoes_avaliacao WHERE id = ?",
                session))
        .isEqualTo(Map.of("preset_id", UUID.fromString(presetA), "blacklist_versao_atual", 1));
    assertThat(
            jdbc.queryForList(
                "SELECT conteudo::text FROM versoes_blacklist_sessao WHERE sessao_id = ?",
                String.class,
                session))
        .containsExactly(snapshot);
  }

  @Test
  @DisplayName("CT-110 — exclusão lógica do preset em uso (PD-08)")
  void ct110ExclusaoDePresetEmUso() throws Exception {
    var presetA = createPreset(professorA(), "Preset a excluir", catalogItem(CHATGPT_SITE));
    var session =
        insertSession(
            registered(TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, PROFESSOR_A_NAME),
            UUID.fromString(presetA),
            "finalizada");
    var snapshot = "{\"items\":[{\"name\":\"ChatGPT\"}]}";
    insertBlacklistVersion(session, 1, snapshot);

    var byOther = send("DELETE", "/api/v1/presets/" + presetA, professorB(), null);
    assertThat(byOther.statusCode()).isEqualTo(403);
    assertThat(json(byOther).path("detail").asString())
        .isEqualTo("Somente o autor pode excluir o preset.");
    assertThat(send("DELETE", "/api/v1/presets/" + presetA, coordinator(), null).statusCode())
        .isEqualTo(403);
    assertThat(excludedAt(presetA)).isNull();

    var deleted = send("DELETE", "/api/v1/presets/" + presetA, professorA(), null);

    assertThat(deleted.statusCode()).isEqualTo(204);
    assertThat(ids(listed(professorB(), "q=" + encode("Preset a excluir"))))
        .doesNotContain(presetA);
    for (var method : List.of("GET", "DELETE")) {
      assertThat(send(method, "/api/v1/presets/" + presetA, professorA(), null).statusCode())
          .isEqualTo(404);
    }
    assertThat(
            send("PUT", "/api/v1/presets/" + presetA, professorA(), presetBody("x")).statusCode())
        .isEqualTo(404);
    assertThat(
            send("POST", "/api/v1/presets/" + presetA + "/copy", professorB(), null).statusCode())
        .isEqualTo(404);
    // O registro, os itens, o vínculo da sessão e a cópia das regras continuam no banco.
    assertThat(excludedAt(presetA)).isNotNull();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM itens_preset WHERE preset_id = ?::uuid",
                Integer.class,
                presetA))
        .isOne();
    assertThat(
            jdbc.queryForObject(
                "SELECT preset_id FROM sessoes_avaliacao WHERE id = ?", UUID.class, session))
        .isEqualTo(UUID.fromString(presetA));
    assertThat(
            jdbc.queryForObject(
                "SELECT conteudo::text FROM versoes_blacklist_sessao WHERE sessao_id = ?",
                String.class,
                session))
        .isEqualTo(snapshot);
  }

  @Test
  @DisplayName("CT-110 — o preset do sistema é usado e copiado, mas não excluído pela API")
  void presetDoSistema() throws Exception {
    var system = UUID.randomUUID();
    jdbc.update(
        """
        INSERT INTO presets_blacklist (id, nome, autor_tipo, criado_em)
        VALUES (?, 'Preset do sistema', 'sistema', ?)
        """,
        system,
        NOW);

    var listed = byId(listed(professorA(), "author=system"), system.toString());
    var edit = send("PUT", "/api/v1/presets/" + system, professorA(), presetBody("Meu"));

    assertThat(listed.path("author_type").asString()).isEqualTo("system");
    assertThat(listed.has("author")).isFalse();
    assertThat(listed.path("owned").asBoolean()).isFalse();
    assertThat(edit.statusCode()).isEqualTo(201);
    assertThat(json(edit).path("origin_preset_id").asString()).isEqualTo(system.toString());
    assertThat(send("DELETE", "/api/v1/presets/" + system, professorA(), null).statusCode())
        .isEqualTo(403);
    assertThat(excludedAt(system.toString())).isNull();
  }

  @Test
  @DisplayName("Autor registrado em Usuarios no primeiro acesso, sem email (SPEC-010, seção 7.4)")
  void registraOAutorNoPrimeiroAcesso() throws Exception {
    var subject = UUID.randomUUID().toString();
    var withoutName = token(subject, "90000077", null, "professor");
    var withoutRegistration =
        token(UUID.randomUUID().toString(), null, "Sem Matrícula", "professor");

    var first = send("POST", "/api/v1/presets", withoutName, presetBody("Primeiro"));
    var second = send("POST", "/api/v1/presets", withoutName, presetBody("Segundo"));
    var rejected = send("POST", "/api/v1/presets", withoutRegistration, presetBody("Recusado"));

    assertThat(first.statusCode()).isEqualTo(201);
    assertThat(second.statusCode()).isEqualTo(201);
    assertThat(
            jdbc.queryForList(
                "SELECT matricula, nome_completo, email FROM usuarios WHERE identity_subject = ?",
                subject))
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.get("matricula")).isEqualTo("90000077");
              assertThat(row.get("nome_completo")).isEqualTo("90000077");
              assertThat(row.get("email")).isNull();
            });
    assertThat(json(second).path("author").path("id").asString())
        .isEqualTo(json(first).path("author").path("id").asString());
    assertThat(rejected.statusCode()).isEqualTo(403);
    assertThat(json(rejected).path("detail").asString())
        .isEqualTo("Não foi possível registrar o usuário: o token não traz uma matrícula válida.");
  }

  @Test
  @DisplayName("SPEC-030 CA-01 — lista paginada por nome, com o total real")
  void spec030Paginacao() throws Exception {
    var owner = newTeacher("Professor Paginação");
    var third = createPreset(owner, "Paginação 3");
    var first = createPreset(owner, "Paginação 1");
    var second = createPreset(owner, "paginação 2");

    var page0 = json(send("GET", "/api/v1/presets?author=mine&size=2", owner, null));
    var page1 = json(send("GET", "/api/v1/presets?author=mine&size=2&page=1", owner, null));
    var beyond = json(send("GET", "/api/v1/presets?author=mine&size=2&page=5", owner, null));

    assertThat(ids(page0.path("items"))).containsExactly(first, second);
    assertThat(page0.path("page").asInt()).isZero();
    assertThat(page0.path("size").asInt()).isEqualTo(2);
    assertThat(page0.path("total_items").asLong()).isEqualTo(3);
    assertThat(page0.path("total_pages").asInt()).isEqualTo(2);
    assertThat(ids(page1.path("items"))).containsExactly(third);
    assertThat(beyond.path("items").isEmpty()).isTrue();
    assertThat(beyond.path("total_items").asLong()).isEqualTo(3);
    var defaults = json(send("GET", "/api/v1/presets", owner, null));
    assertThat(defaults.path("page").asInt()).isZero();
    assertThat(defaults.path("size").asInt()).isEqualTo(50);
    for (var invalid :
        List.of(
            "size=0",
            "size=201",
            "page=-1",
            "author=todos",
            "catalog_item_id=nao-e-uuid",
            "q=" + "x".repeat(151))) {
      assertThat(send("GET", "/api/v1/presets?" + invalid, owner, null).statusCode())
          .as(invalid)
          .isEqualTo(400);
    }
  }

  @Test
  @DisplayName("SPEC-030 CA-02 — busca por trecho do nome, sem diferenciar maiúsculas")
  void spec030BuscaPorNome() throws Exception {
    var owner = newTeacher("Professor Busca");
    var exam = createPreset(owner, "Prova de Cálculo Diferencial");
    var percent = createPreset(owner, "Desconto 50% e mais_um");
    createPreset(owner, "Outro qualquer");

    assertThat(ids(listed(owner, "author=mine&q=" + encode("  cálculo DIF "))))
        .containsExactly(exam);
    assertThat(ids(listed(owner, "author=mine&q=" + encode("%")))).containsExactly(percent);
    assertThat(ids(listed(owner, "author=mine&q=" + encode("_")))).containsExactly(percent);
    assertThat(ids(listed(owner, "author=mine&q=" + encode("   ")))).hasSize(3);
  }

  @Test
  @DisplayName("SPEC-030 CA-03 — filtro por autoria: meus, do sistema e de outros professores")
  void spec030FiltroPorAutor() throws Exception {
    var owner = newTeacher("Professor Autoria");
    var mine = createPreset(owner, "Autoria própria SPEC-030");
    var ofA = createPreset(professorA(), "Autoria de A SPEC-030");

    assertThat(ids(listed(owner, "author=mine"))).containsExactly(mine);
    var system = listed(owner, "author=system");
    assertThat(ids(system)).contains(SYSTEM_PRESET_NO_AI, SYSTEM_PRESET_NO_AI_NO_CHAT);
    system.forEach(preset -> assertThat(preset.path("author_type").asString()).isEqualTo("system"));
    var others = listed(owner, "author=others&q=" + encode("SPEC-030"));
    assertThat(ids(others)).containsExactly(ofA);
    others.forEach(
        preset -> assertThat(preset.path("author_type").asString()).isEqualTo("teacher"));

    // Quem ainda não tem registro não tem presets, mas vê os dos outros professores.
    var unregistered = newTeacher("Professor Sem Registro");
    assertThat(listed(unregistered, "author=mine").isEmpty()).isTrue();
    assertThat(ids(listed(unregistered, "author=others&q=" + encode("SPEC-030"))))
        .containsExactlyInAnyOrder(mine, ofA);
  }

  @Test
  @DisplayName("SPEC-030 CA-04 — filtro pelos presets que contêm um item do catálogo")
  void spec030FiltroPorItemDoCatalogo() throws Exception {
    var owner = newTeacher("Professor Catálogo");
    var withItem =
        createPreset(
            owner, "Com Copilot", catalogItem(COPILOT_EXTENSION), catalogItem(CHATGPT_SITE));
    createPreset(owner, "Sem Copilot", catalogItem(CHATGPT_SITE));

    assertThat(ids(listed(owner, "author=mine&catalog_item_id=" + COPILOT_EXTENSION)))
        .containsExactly(withItem);
    assertThat(listed(owner, "catalog_item_id=" + UUID.randomUUID()).isEmpty()).isTrue();
    var combined =
        listed(owner, "author=system&catalog_item_id=" + CHATGPT_SITE + "&q=" + encode("sem IA"));
    assertThat(ids(combined)).contains(SYSTEM_PRESET_NO_AI);
  }

  @Test
  @DisplayName("SPEC-030 CA-05 — owned indica se o usuário do token é o autor")
  void spec030Owned() throws Exception {
    var created = send("POST", "/api/v1/presets", professorA(), presetBody("Owned SPEC-030 de A"));
    var presetA = json(created).path("id").asString();

    assertThat(json(created).path("owned").asBoolean()).isTrue();
    assertThat(
            json(send("GET", "/api/v1/presets/" + presetA, professorA(), null))
                .path("owned")
                .asBoolean())
        .isTrue();
    assertThat(
            json(send("GET", "/api/v1/presets/" + presetA, professorB(), null))
                .path("owned")
                .asBoolean())
        .isFalse();
    assertThat(
            byId(listed(professorA(), "q=" + encode("Owned SPEC-030")), presetA)
                .path("owned")
                .asBoolean())
        .isTrue();
    var copy = send("POST", "/api/v1/presets/" + presetA + "/copy", professorB(), null);
    assertThat(json(copy).path("owned").asBoolean()).isTrue();
    listed(professorA(), "author=system")
        .forEach(preset -> assertThat(preset.path("owned").asBoolean()).isFalse());
  }

  @Test
  @DisplayName("SPEC-030 CA-06 — a cópia por edição precisa de um nome diferente do original")
  void spec030NomeDaCopia() throws Exception {
    var presetA = createPreset(professorA(), "Nome Repetido", catalogItem(CHATGPT_SITE));
    var originalRow = presetRow(presetA);
    var before = presetCount();

    var sameName =
        send(
            "PUT",
            "/api/v1/presets/" + presetA,
            professorB(),
            presetBody("  nome REPETIDO ", catalogItem(CLAUDE_PROGRAM)));

    assertThat(sameName.statusCode()).isEqualTo(422);
    assertThat(errors(json(sameName)))
        .containsExactly(
            Map.of("field", "name", "message", "altere o nome para criar a sua cópia"));
    assertThat(presetCount()).isEqualTo(before);
    assertThat(presetRow(presetA)).isEqualTo(originalRow);

    var renamed =
        send(
            "PUT",
            "/api/v1/presets/" + presetA,
            professorB(),
            presetBody(PROFESSOR_B_NAME + " - Nome Repetido", catalogItem(CHATGPT_SITE)));
    assertThat(renamed.statusCode()).isEqualTo(201);
    assertThat(json(renamed).path("owned").asBoolean()).isTrue();

    // O autor mantém o nome no próprio preset.
    var own =
        send(
            "PUT",
            "/api/v1/presets/" + presetA,
            professorA(),
            presetBody("Nome Repetido", catalogItem(CLAUDE_PROGRAM)));
    assertThat(own.statusCode()).isEqualTo(200);

    // Vale também para o preset do sistema.
    var systemName =
        jdbc.queryForObject(
            "SELECT nome FROM presets_blacklist WHERE id = ?::uuid",
            String.class,
            SYSTEM_PRESET_NO_AI);
    assertThat(
            send(
                    "PUT",
                    "/api/v1/presets/" + SYSTEM_PRESET_NO_AI,
                    professorA(),
                    presetBody(systemName))
                .statusCode())
        .isEqualTo(422);
  }

  /** Itens da página pedida, até 200. */
  private JsonNode listed(String token, String query) throws Exception {
    var response = send("GET", "/api/v1/presets?size=200&" + query, token, null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    return json(response).path("items");
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  /** Professor novo, sem registro em Usuarios até o primeiro acesso de escrita. */
  private static String newTeacher(String name) {
    return token(
        UUID.randomUUID().toString(),
        String.valueOf(NEXT_REGISTRATION.getAndIncrement()),
        name,
        "professor");
  }

  private String createPreset(String token, String name, String... items) throws Exception {
    var response = send("POST", "/api/v1/presets", token, presetBody(name, items));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    return json(response).path("id").asString();
  }

  /**
   * {@code Usuarios.id} do usuário, com os mesmos dados do token. Quando ele ainda não acessou a
   * API, a linha é criada como o registro do primeiro acesso a criaria.
   */
  private UUID registered(String subject, String registration, String name) {
    jdbc.update(
        """
        INSERT INTO usuarios (id, identity_subject, matricula, nome_completo, criado_em)
        VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
        """,
        UUID.randomUUID(),
        subject,
        registration,
        name,
        NOW);
    return jdbc.queryForObject(
        "SELECT id FROM usuarios WHERE identity_subject = ?", UUID.class, subject);
  }

  private UUID insertCatalogItem(boolean active) {
    var id = UUID.randomUUID();
    jdbc.update(
        """
        INSERT INTO catalogo_itens_blacklist (id, nome, categoria, regras, ativo, criado_em)
        VALUES (?, 'Item fictício', 'site', '{"domains":["inativo.exemplo.invalid"]}', ?, ?)
        """,
        id,
        active,
        NOW);
    return id;
  }

  private UUID insertSession(UUID professorId, UUID presetId, String status) {
    var id = UUID.randomUUID();
    jdbc.update(
        """
        INSERT INTO sessoes_avaliacao (id, professor_id, preset_id, titulo_avaliacao, turma,
            status, horario_limite, codigo_acesso_hash, codigo_acesso_gerado_em,
            blacklist_versao_atual, criado_em)
        VALUES (?, ?, ?, 'Avaliação exemplo', 'Turma exemplo', ?::status_sessao_avaliacao, ?,
            ?, ?, 1, ?)
        """,
        id,
        professorId,
        presetId,
        status,
        NOW.plusHours(2),
        UUID.randomUUID().toString(),
        NOW,
        NOW);
    return id;
  }

  private void insertBlacklistVersion(UUID sessionId, int version, String content) {
    jdbc.update(
        """
        INSERT INTO versoes_blacklist_sessao (id, sessao_id, versao, conteudo, assinatura, criado_em)
        VALUES (?, ?, ?, ?::json, 'assinatura-de-teste', ?)
        """,
        UUID.randomUUID(),
        sessionId,
        version,
        content,
        NOW);
  }

  private Map<String, Object> presetRow(String id) {
    var row =
        jdbc.queryForMap(
            """
            SELECT p.nome, p.autor_id, p.origem_preset_id, p.atualizado_em, p.excluido_em,
                (SELECT string_agg(i.id::text || coalesce(i.catalogo_item_id::text, '')
                    || coalesce(i.valor_livre, ''), ',' ORDER BY i.id)
                 FROM itens_preset i WHERE i.preset_id = p.id) AS itens
            FROM presets_blacklist p WHERE p.id = ?::uuid
            """,
            id);
    return row;
  }

  private Object excludedAt(String id) {
    return jdbc.queryForObject(
        "SELECT excluido_em FROM presets_blacklist WHERE id = ?::uuid", Object.class, id);
  }

  private int presetCount() {
    return jdbc.queryForObject("SELECT count(*) FROM presets_blacklist", Integer.class);
  }

  private static String presetBody(String name, String... items) {
    return "{\"name\":\"" + name + "\",\"items\":[" + String.join(",", items) + "]}";
  }

  private static String catalogItem(String id) {
    return "{\"catalog_item_id\":\"" + id + "\"}";
  }

  private static String freeItem(String type, String value) {
    return "{\"free_item\":{\"type\":\"" + type + "\",\"value\":\"" + value + "\"}}";
  }

  private static String professorA() {
    return token(
        TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, PROFESSOR_A_NAME, "professor");
  }

  private static String professorB() {
    return token(
        TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, PROFESSOR_B_NAME, "professor");
  }

  private static String coordinator() {
    return token(
        TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, COORDINATOR_NAME, "coordenador");
  }

  private static String token(String subject, String registration, String name, String role) {
    return FakeIssuer.shared()
        .accessToken(
            claims -> {
              claims
                  .subject(subject)
                  .claim("matricula", registration)
                  .claim("realm_access", Map.of("roles", List.of(role, FakeIssuer.DEFAULT_ROLES)));
              if (name != null) {
                claims.claim("name", name);
              }
            });
  }

  private HttpResponse<String> send(String method, String path, String token, String body)
      throws Exception {
    var builder =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(10))
            .header("Authorization", "Bearer " + token)
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
    if (body != null) {
      builder.header("Content-Type", "application/json");
    }
    return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static JsonNode json(HttpResponse<String> response) {
    return ApiHttpTest.json(response.body());
  }

  private static JsonNode byId(JsonNode array, String id) {
    for (var node : array) {
      if (node.path("id").asString().equals(id)) {
        return node;
      }
    }
    throw new AssertionError("Id ausente na resposta: " + id);
  }

  private static List<String> ids(JsonNode array) {
    var ids = new ArrayList<String>();
    array.forEach(node -> ids.add(node.path("id").asString()));
    return ids;
  }

  private static List<String> itemIds(JsonNode preset) {
    return ids(preset.path("items"));
  }

  /** {@code catalog:<id>} ou {@code <tipo>:<valor>}, na ordem da resposta. */
  private static List<String> itemSummaries(JsonNode preset) {
    var summaries = new ArrayList<String>();
    for (var item : preset.path("items")) {
      assertThat(item.has("catalog_item")).isNotEqualTo(item.has("free_item"));
      summaries.add(
          item.has("catalog_item")
              ? "catalog:" + item.path("catalog_item").path("id").asString()
              : item.path("free_item").path("type").asString()
                  + ":"
                  + item.path("free_item").path("value").asString());
    }
    return summaries;
  }

  private static List<String> texts(JsonNode array) {
    var texts = new ArrayList<String>();
    array.forEach(node -> texts.add(node.asString()));
    return texts;
  }

  private static List<Map<String, String>> errors(JsonNode problem) {
    var errors = new ArrayList<Map<String, String>>();
    problem
        .path("errors")
        .forEach(
            error ->
                errors.add(
                    Map.of(
                        "field", error.path("field").asString(),
                        "message", error.path("message").asString())));
    return errors;
  }
}
