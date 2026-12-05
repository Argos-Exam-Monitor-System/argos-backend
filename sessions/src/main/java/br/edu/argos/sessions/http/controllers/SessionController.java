package br.edu.argos.sessions.http.controllers;

import br.edu.argos.sessions.domain.exceptions.SessionException;
import br.edu.argos.sessions.http.dto.Examples;
import br.edu.argos.sessions.http.dto.SessionDtos.AccessCode;
import br.edu.argos.sessions.http.dto.SessionDtos.DeadlineUpdateRequest;
import br.edu.argos.sessions.http.dto.SessionDtos.Session;
import br.edu.argos.sessions.http.dto.SessionDtos.SessionCreateRequest;
import br.edu.argos.sessions.http.dto.SessionDtos.SessionCreated;
import br.edu.argos.sessions.http.dto.SessionDtos.SessionUpdateRequest;
import br.edu.argos.sessions.http.dto.SharedSchemas.Page;
import br.edu.argos.sessions.http.dto.SharedSchemas.SessionStatus;
import br.edu.argos.sessions.http.mappers.SessionHttpMapper;
import br.edu.argos.sessions.usecases.ChangeDeadlineUseCase;
import br.edu.argos.sessions.usecases.ChangePresetUseCase;
import br.edu.argos.sessions.usecases.CreateSessionUseCase;
import br.edu.argos.sessions.usecases.EndSessionUseCase;
import br.edu.argos.sessions.usecases.GetSessionUseCase;
import br.edu.argos.sessions.usecases.ListSessionsUseCase;
import br.edu.argos.sessions.usecases.RegenerateCodeUseCase;
import br.edu.argos.sessions.usecases.StartSessionUseCase;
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
import java.net.URI;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ciclo de vida da sessão de avaliação (T13; SPEC-011). As anotações do contrato são as da T05
 * (SPEC-006), para que o {@code openapi.json} não mude. O acesso por papel e dono é da SPEC-007.
 */
@RestController
@RequestMapping(SessionController.BASE_PATH)
@Tag(name = "Sessions")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class SessionController {

  static final String BASE_PATH = "/api/v1/sessions";

  private final ListSessionsUseCase listSessions;
  private final CreateSessionUseCase createSession;
  private final GetSessionUseCase getSession;
  private final ChangePresetUseCase changePreset;
  private final RegenerateCodeUseCase regenerateCode;
  private final StartSessionUseCase startSession;
  private final EndSessionUseCase endSession;
  private final ChangeDeadlineUseCase changeDeadline;

  SessionController(
      ListSessionsUseCase listSessions,
      CreateSessionUseCase createSession,
      GetSessionUseCase getSession,
      ChangePresetUseCase changePreset,
      RegenerateCodeUseCase regenerateCode,
      StartSessionUseCase startSession,
      EndSessionUseCase endSession,
      ChangeDeadlineUseCase changeDeadline) {
    this.listSessions = listSessions;
    this.createSession = createSession;
    this.getSession = getSession;
    this.changePreset = changePreset;
    this.regenerateCode = regenerateCode;
    this.startSession = startSession;
    this.endSession = endSession;
    this.changeDeadline = changeDeadline;
  }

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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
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
    var result = listSessions.execute(SessionHttpMapper.toStatus(status), page, size);
    return SessionHttpMapper.toPage(result);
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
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
  ResponseEntity<SessionCreated> createSession(@Valid @RequestBody SessionCreateRequest request) {
    var created = handle(() -> createSession.execute(SessionHttpMapper.toDraft(request)));
    var body = SessionHttpMapper.toCreated(created);
    return ResponseEntity.created(URI.create(BASE_PATH + "/" + body.id())).body(body);
  }

  @GetMapping("/{id}")
  @Operation(
      summary = "Consultar uma sessão",
      description = "Professor dono; coordenador em modo consulta (RN-11). Rota Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  Session getSession(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id) {
    return SessionHttpMapper.toResponse(handle(() -> getSession.execute(id)));
  }

  @PatchMapping("/{id}")
  @Operation(
      summary = "Trocar o preset antes do início",
      description = "Só o professor dono. Grava uma nova versão da blacklist (T13). Rota Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão atualizada.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão já iniciada.")
  @ApiResponse(responseCode = "422", description = "Proposta: preset inexistente ou excluído.")
  Session updateSession(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody SessionUpdateRequest request) {
    return SessionHttpMapper.toResponse(handle(() -> changePreset.execute(id, request.presetId())));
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Novo código em texto.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão finalizada.")
  AccessCode regenerateCode(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id) {
    return SessionHttpMapper.toAccessCode(handle(() -> regenerateCode.execute(id)));
  }

  @PostMapping("/{id}/start")
  @Operation(
      summary = "Iniciar a sessão",
      description = "Só o professor dono. O estado passa para `in_progress` (RF-13).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão iniciada.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "A sessão não está no estado `created`.")
  Session startSession(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id) {
    return SessionHttpMapper.toResponse(handle(() -> startSession.execute(id)));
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão finalizada.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão já finalizada.")
  Session endSession(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id) {
    return SessionHttpMapper.toResponse(handle(() -> endSession.execute(id)));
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Sessão com o novo horário-limite.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido ou horário no passado.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "409", description = "Sessão finalizada.")
  Session updateDeadline(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody DeadlineUpdateRequest request) {
    return SessionHttpMapper.toResponse(
        handle(() -> changeDeadline.execute(id, request.deadline())));
  }

  private static <T> T handle(Supplier<T> action) {
    try {
      return action.get();
    } catch (SessionException exception) {
      throw SessionProblems.translate(exception);
    }
  }
}
