package br.edu.argos.contract.enrollment;

import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.enrollment.EnrollmentDtos.EnrollmentRequest;
import br.edu.argos.contract.enrollment.EnrollmentDtos.EnrollmentResponse;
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

/** Contrato de exemplo do ingresso (SPEC-006). A regra é da T14. */
@RestController
@ExampleContract
@RequestMapping("/api/v1/enrollments")
@Tag(name = "Enrollments")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class EnrollmentController {

  static final EnrollmentResponse ENROLLMENT =
      new EnrollmentResponse(
          ExampleValues.PARTICIPATION, ExampleValues.CONNECTION, ParticipationStatus.pending);

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Solicitar ingresso em uma sessão",
      description =
          "Cria a participação pendente e a conexão deste computador (T14). O participante vem do"
              + " token; código, aceite, computador, usuário do Windows e situação inicial vêm do"
              + " corpo. Depois de uma recusa, a mesma participação volta a `pending` (PD-09 do"
              + " Plano v5.6).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(responseCode = "201", description = "Pedido registrado como pendente.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(
      responseCode = "409",
      description = "Proposta: participação já aprovada nesta sessão.")
  @ApiResponse(
      responseCode = "422",
      description = "Proposta: código inexistente ou de sessão finalizada (RN-02).")
  EnrollmentResponse enroll(@Valid @RequestBody EnrollmentRequest request) {
    return ENROLLMENT;
  }
}
