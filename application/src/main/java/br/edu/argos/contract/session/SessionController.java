package br.edu.argos.contract.session;

import br.edu.argos.contract.common.CommonDtos.Page;
import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.session.SessionDtos.AccessCode;
import br.edu.argos.contract.session.SessionDtos.DeadlineUpdateRequest;
import br.edu.argos.contract.session.SessionDtos.Session;
import br.edu.argos.contract.session.SessionDtos.SessionCreateRequest;
import br.edu.argos.contract.session.SessionDtos.SessionCreated;
import br.edu.argos.contract.session.SessionDtos.SessionUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo do ciclo de vida da sessão (T13) (SPEC-006). */
@RestController
@ExampleContract
@RequestMapping("/api/v1/sessions")
@Tag(name = "Sessions")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
public class SessionController {

  public static final UserRef TEACHER =
      new UserRef(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME);

  /** Sessão de exemplo, também usada pela coordenação. */
  public static final Session SESSION =
      new Session(
          ExampleValues.SESSION,
          ExampleValues.SESSION_TITLE,
          ExampleValues.CLASS_GROUP,
          "Avaliação prática de laços e funções.",
          ExampleValues.at(ExampleValues.DEADLINE),
          ExampleValues.PRESET,
          SessionStatus.in_progress,
          null,
          1,
          TEACHER,
          ExampleValues.at(ExampleValues.CREATED_AT),
          ExampleValues.at(ExampleValues.CODE_GENERATED_AT),
          ExampleValues.at(ExampleValues.STARTED_AT),
          null);

  static final SessionCreated CREATED =
      new SessionCreated(
          ExampleValues.SESSION,
          ExampleValues.SESSION_TITLE,
          ExampleValues.CLASS_GROUP,
          "Avaliação prática de laços e funções.",
          ExampleValues.at(ExampleValues.DEADLINE),
          ExampleValues.PRESET,
          SessionStatus.created,
          1,
          TEACHER,
          ExampleValues.at(ExampleValues.CREATED_AT),
          ExampleValues.at(ExampleValues.CREATED_AT),
          ExampleValues.ACCESS_CODE);

  static final AccessCode CODE =
      new AccessCode(ExampleValues.ACCESS_CODE, ExampleValues.at(ExampleValues.CODE_GENERATED_AT));

  @GetMapping
  @Operation(
      summary = "Listar as sessões do professor",
      description =
          "Somente as sessões do usuário do token, inclusive para o coordenador. A visão"
              + " institucional fica em /api/v1/coordination/sessions (Proposta).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Página de sessões.")
  @ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.")
  Page<Session> listSessions(
      @Parameter(description = "Filtra pelo estado (Proposta).") @RequestParam(required = false)
          SessionStatus status,
      @Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0)
          int page,
      @Parameter(description = "Tamanho da página.")
          @RequestParam(defaultValue = "50")
          @Min(1)
          @Max(200)
          int size) {
    return Page.single(SESSION);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Criar uma sessão",
      description =
          "Cria a sessão no estado `created`, gera o código e grava a versão 1 da blacklist:"
              + " itens do preset mais os sinais gerais (RN-19, T13). O professor é o usuário do"
              + " token.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "201",
      description = "Sessão criada, com o código em texto.",
      headers =
          @Header(
              name = "Location",
              description = "URL da sessão (Proposta).",
              schema = @Schema(type = "string")))
  @ApiResponse(responseCode = "400", description = "Corpo inválido ou campo obrigatório ausente.")
  @ApiResponse(responseCode = "422", description = "Proposta: preset inexistente ou excluído.")
  SessionCreated createSession(@Valid @RequestBody SessionCreateRequest request) {
    return CREATED;
  }

  @GetMapping("/{id}")
  @Operation(
      summary = "Consultar uma sessão",
      description = "Professor dono; coordenador em modo consulta (RN-11). Rota Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  Session getSession(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    return SESSION;
  }

  @PatchMapping("/{id}")
  @Operation(
      summary = "Trocar o preset antes do início",
      description = "Só o professor dono. Grava uma nova versão da blacklist (T13). Rota Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão atualizada.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão já iniciada.")
  @ApiResponse(responseCode = "422", description = "Proposta: preset inexistente ou excluído.")
  Session updateSession(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody SessionUpdateRequest request) {
    return SESSION;
  }

  @PostMapping("/{id}/code")
  @Operation(
      summary = "Gerar um novo código de ingresso",
      description =
          "Só o professor dono. Invalida o código anterior (RF-12). O código é aceito até o"
              + " encerramento e é único entre sessões não finalizadas (PD-18 do Plano v5.6).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Novo código em texto.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão finalizada.")
  AccessCode regenerateCode(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    return CODE;
  }

  @PostMapping("/{id}/start")
  @Operation(
      summary = "Iniciar a sessão",
      description = "Só o professor dono. O estado passa para `in_progress` (RF-13).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão iniciada.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "A sessão não está no estado `created`.")
  Session startSession(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    return SESSION;
  }

  @PostMapping("/{id}/end")
  @Operation(
      summary = "Encerrar a sessão",
      description =
          "Só o professor dono. Encerra a autorização de monitoramento (RF-15, RN-07). O"
              + " encerramento automático no horário-limite é da T13.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão finalizada.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão já finalizada.")
  Session endSession(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    return SESSION;
  }

  @PatchMapping("/{id}/deadline")
  @Operation(
      summary = "Alterar o horário-limite",
      description =
          "Só o professor dono. Os clientes recebem o novo horário no heartbeat seguinte (RF-14,"
              + " CT-017).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão com o novo horário-limite.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido ou horário no passado.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão finalizada.")
  Session updateDeadline(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody DeadlineUpdateRequest request) {
    return SESSION;
  }
}
