package br.edu.argos.config;

import br.edu.argos.contract.common.ContractRoles;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Documento OpenAPI do contrato v1 (SPEC-006). Só é carregado com o springdoc ligado, o que
 * acontece apenas no profile local. As convenções de papéis e de erros ficam aqui para que os
 * controllers usem somente as anotações padrão e possam migrar para o módulo dono.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
class OpenApiConfiguration {

  static final String PROBLEM_MEDIA_TYPE = "application/problem+json";
  private static final String PROBLEM_SCHEMA = "Problem";
  private static final String VALIDATION_PROBLEM_SCHEMA = "ValidationProblem";
  private static final String FIELD_ERROR_SCHEMA = "FieldError";
  private static final String SCHEMA_REF_PREFIX = "#/components/schemas/";

  private static final Map<String, String[]> PROBLEMS =
      Map.of(
          "400",
          new String[] {
            "validation-error", "Requisição inválida", "Um ou mais campos são inválidos."
          },
          "401",
          new String[] {
            "unauthorized", "Não autenticado", "Credencial ausente, inválida ou expirada."
          },
          "403",
          new String[] {
            "forbidden",
            "Acesso negado",
            "O papel ou a propriedade do recurso não permite esta operação."
          },
          "404",
          new String[] {
            "not-found",
            "Recurso não encontrado",
            "O recurso não existe ou não está visível para o usuário."
          },
          "409",
          new String[] {
            "conflict", "Conflito de estado", "A operação conflita com o estado atual do recurso."
          },
          "422",
          new String[] {
            "unprocessable",
            "Requisição não processável",
            "Os dados são válidos, mas não podem ser aplicados."
          },
          "429",
          new String[] {
            "rate-limited",
            "Muitas requisições",
            "Limite temporário atingido. Aguarde o tempo indicado em Retry-After."
          },
          "503",
          new String[] {
            "service-unavailable",
            "Serviço indisponível",
            "Tente novamente depois do tempo indicado em Retry-After."
          });

  @Bean
  OpenAPI argosOpenApi() {
    // O stream documenta as mensagens no 200; o tipo de retorno não vira schema.
    SpringDocUtils.getConfig().addResponseTypeToIgnore(SseEmitter.class);
    return new OpenAPI()
        .info(
            new Info()
                .title("ARGOS API")
                .version("1.0.0")
                .description(
                    "Contrato v1 da API central do ARGOS (SPEC-006, issue #6). As respostas são"
                        + " exemplos fixos: cada rota ganha a regra na sua tarefa. Nesta versão"
                        + " todas as rotas respondem 403 até a T07 liberar o acesso por papel."
                        + " JSON em snake_case, ids UUID e datas ISO-8601 em UTC. Eventos e"
                        + " alertas são insumos para análise humana e não determinam fraude."))
        // Relativo: o "Try it out" usa a mesma origem em que o Swagger foi aberto (revisão de
        // 02/12). Um endereço fixo bloquearia por CORS quem abrisse por 127.0.0.1.
        .servers(List.of(new Server().url("/").description("Mesma origem do Swagger")))
        .tags(
            List.of(
                tag("Enrollments", "Ingresso do participante pelo cliente (T14)."),
                tag("Connections", "Heartbeat, lote de eventos e chave pública (T15 e T20)."),
                tag("Catalog", "Catálogo de itens de blacklist (T12)."),
                tag("Presets", "Presets de blacklist (T12)."),
                tag("Sessions", "Ciclo de vida da sessão (T13)."),
                tag("Participations", "Aprovação, recusa e troca de computador (T14 e T54)."),
                tag("Events", "Eventos e alertas da sessão (T21)."),
                tag("Stream", "Atualizações da sessão por SSE (T21)."),
                tag("Reports", "Relatórios em PDF (T27)."),
                tag("Evidence", "Prints das evidências, entregues pela API (T23)."),
                tag("Coordination", "Consulta institucional de sessões (T28)."),
                tag("Audit", "Trilha de auditoria (T52)."),
                tag("Internal", "Dados para o Serviço de Relatórios, por API key (T51).")))
        .components(
            new Components()
                .addSecuritySchemes(
                    ContractRoles.BEARER_SCHEME,
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description(
                            "Token emitido pelo Keycloak (realm argos-dev no ambiente local)."
                                + " Papéis: professor, coordenador e participante. Cada"
                                + " operação lista os papéis em x-argos-roles. Validação: T07."))
                .addSecuritySchemes(
                    ContractRoles.API_KEY_SCHEME,
                    new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name("X-API-Key")
                        .description(
                            "Chave do Serviço de Relatórios. Vale só em /api/v1/internal/**,"
                                + " onde o JWT não vale. Validação: T51.")));
  }

  /** Aplica as convenções de papéis e de erros a todas as operações. */
  @Bean
  OpenApiCustomizer argosContractConventions() {
    return openApi -> {
      // Os schemas de erro entram aqui: o springdoc remove schemas sem referência antes de
      // executar os customizers, e as referências só são criadas abaixo.
      openApi
          .getComponents()
          .addSchemas(FIELD_ERROR_SCHEMA, fieldErrorSchema())
          .addSchemas(PROBLEM_SCHEMA, problemSchema(false))
          .addSchemas(VALIDATION_PROBLEM_SCHEMA, problemSchema(true));
      openApi
          .getPaths()
          .forEach(
              (path, item) ->
                  item.readOperations().forEach(operation -> applyConventions(path, operation)));
    };
  }

  private static void applyConventions(String path, Operation operation) {
    describeRoles(operation);
    var responses = operation.getResponses();
    if (usesScheme(operation, ContractRoles.BEARER_SCHEME)) {
      addIfMissing(responses, "401", "Token ausente, inválido ou expirado.");
      addIfMissing(responses, "403", "Papel ou propriedade do recurso não permite a operação.");
    }
    if (usesScheme(operation, ContractRoles.API_KEY_SCHEME)) {
      addIfMissing(responses, "401", "API key ausente ou inválida.");
    }
    responses.forEach(
        (status, response) -> {
          if (PROBLEMS.containsKey(status)) {
            describeProblem(path, status, response);
          }
        });
  }

  private static void describeRoles(Operation operation) {
    var extensions = operation.getExtensions();
    if (extensions == null
        || !(extensions.get(ContractRoles.EXTENSION) instanceof Iterable<?> roles)) {
      return;
    }
    // parseValue entrega um array JSON do swagger-core; cada elemento é um texto entre aspas.
    var names = new ArrayList<String>();
    roles.forEach(role -> names.add(String.valueOf(role).replace("\"", "")));
    var line = "**Papéis:** " + String.join(", ", names) + ".";
    var description = operation.getDescription();
    operation.setDescription(
        description == null || description.isBlank() ? line : line + "\n\n" + description);
  }

  private static boolean usesScheme(Operation operation, String scheme) {
    return operation.getSecurity() != null
        && operation.getSecurity().stream()
            .anyMatch((SecurityRequirement requirement) -> requirement.containsKey(scheme));
  }

  private static void addIfMissing(ApiResponses responses, String status, String description) {
    if (!responses.containsKey(status)) {
      responses.addApiResponse(status, new ApiResponse().description(description));
    }
  }

  private static void describeProblem(String path, String status, ApiResponse response) {
    var validation = "400".equals(status) || "422".equals(status);
    var problem = PROBLEMS.get(status);
    Map<String, Object> example = new LinkedHashMap<>();
    example.put("type", "urn:argos:problem:" + problem[0]);
    example.put("title", problem[1]);
    example.put("status", Integer.valueOf(status));
    example.put("detail", problem[2]);
    example.put("instance", path);
    if (validation) {
      example.put(
          "errors", List.of(Map.of("field", "nome_do_campo", "message", "não deve ser nulo")));
    }
    var schema =
        new Schema<>()
            .$ref(SCHEMA_REF_PREFIX + (validation ? VALIDATION_PROBLEM_SCHEMA : PROBLEM_SCHEMA));
    response.setContent(
        new Content()
            .addMediaType(PROBLEM_MEDIA_TYPE, new MediaType().schema(schema).example(example)));
    if ("429".equals(status) || "503".equals(status)) {
      response.addHeaderObject(
          "Retry-After",
          new Header()
              .description("Segundos até a próxima tentativa.")
              .schema(new IntegerSchema().example(10)));
    }
  }

  private static Schema<?> fieldErrorSchema() {
    return new ObjectSchema()
        .description("Erro de um campo do corpo ou de um parâmetro.")
        .addProperty("field", new StringSchema().description("Campo em snake_case."))
        .addProperty("message", new StringSchema().description("Mensagem em português."))
        .required(List.of("field", "message"));
  }

  private static Schema<?> problemSchema(boolean validation) {
    var schema =
        new ObjectSchema()
            .description(
                validation
                    ? "ProblemDetail (RFC 9457) com a extensão errors, usado em 400 e 422."
                    : "ProblemDetail (RFC 9457).")
            .addProperty(
                "type",
                new StringSchema()
                    .description("URN do problema: urn:argos:problem:<slug> (Proposta).")
                    .example("urn:argos:problem:not-found"))
            .addProperty("title", new StringSchema().description("Resumo em português."))
            .addProperty("status", new IntegerSchema().description("Status HTTP."))
            .addProperty("detail", new StringSchema().description("Explicação em português."))
            .addProperty(
                "instance", new StringSchema().description("Caminho da requisição que falhou."));
    if (validation) {
      schema.addProperty(
          "errors",
          new ArraySchema()
              .items(new Schema<>().$ref(SCHEMA_REF_PREFIX + FIELD_ERROR_SCHEMA))
              .description("Campos rejeitados."));
    }
    return schema.required(List.of("type", "title", "status"));
  }

  private static Tag tag(String name, String description) {
    return new Tag().name(name).description(description);
  }
}
