package br.edu.argos.participation.http.controllers;

import br.edu.argos.participation.http.dto.EnrollmentDtos.EnrollmentRequest;
import br.edu.argos.participation.http.dto.EnrollmentDtos.EnrollmentResponse;
import br.edu.argos.participation.http.mappers.ParticipationHttpMapper;
import br.edu.argos.participation.usecases.EnrollUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Pedido de ingresso do participante (T14; SPEC-013). As anotações do contrato são as da T05
 * (SPEC-006); o acesso por papel é da SPEC-007.
 */
@RestController
@RequestMapping("/api/v1/enrollments")
@Tag(name = "Enrollments")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class EnrollmentController {

  private final EnrollUseCase enroll;
  private final ParticipationHttpMapper mapper;

  EnrollmentController(EnrollUseCase enroll, ParticipationHttpMapper mapper) {
    this.enroll = enroll;
    this.mapper = mapper;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Solicitar ingresso em uma sessão",
      description =
          "Cria a participação pendente e a conexão deste computador (T14). O participante vem do"
              + " token; código, aceite, computador, usuário do Windows e situação inicial vêm do"
              + " corpo. Depois de uma recusa, a mesma participação volta a `pending` (PD-09 do"
              + " Plano v5.6). Com a participação já aprovada (T54, API-Q-04): no computador da"
              + " conexão em uso, devolve a mesma conexão e `approved`, sem nova aprovação"
              + " (RF-22); em outro computador, cria uma conexão nova na mesma participação, que"
              + " aguarda a autorização da troca pelo professor e responde `pending` até lá"
              + " (RN-22).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "201",
      description =
          "Pedido registrado. `status` é o estado visto por esta conexão: `pending` enquanto o"
              + " professor não aprova o ingresso ou não autoriza a troca de computador.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(
      responseCode = "422",
      description =
          "Código inexistente ou de sessão finalizada, com a mesma mensagem nos dois casos (RN-02,"
              + " API-Q-05).")
  EnrollmentResponse enroll(@Valid @RequestBody EnrollmentRequest request) {
    return mapper.toResponse(
        ParticipationProblems.handle(() -> enroll.execute(mapper.toCommand(request))));
  }
}
