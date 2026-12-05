package br.edu.argos.contract.participation;

import br.edu.argos.contract.common.ContractEnums.ConnectionStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.enrollment.EnrollmentDtos.BrowserExtensionInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.InitialState;
import br.edu.argos.contract.enrollment.EnrollmentDtos.MonitorInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.NetworkInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.NetworkInterfaceInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.ProgramInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.ProxyInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.VsCodeExtensionInfo;
import br.edu.argos.contract.participation.ParticipationDtos.ComputerRef;
import br.edu.argos.contract.participation.ParticipationDtos.ParticipationConnection;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contrato de exemplo da troca de computador (T54) (SPEC-006). As rotas da T14 estão no módulo
 * {@code participation} (SPEC-013).
 */
@RestController
@ExampleContract
@Tag(name = "Participations")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class ComputerSwitchController {

  static final InitialState INITIAL_STATE =
      new InitialState(
          List.of(
              new ProgramInfo(
                  "Code.exe",
                  "C:\\Program Files\\Microsoft VS Code\\Code.exe",
                  "Code.exe",
                  "Microsoft Corporation")),
          List.of(
              new BrowserExtensionInfo(
                  "chrome", "aaaabbbbccccddddeeeeffffgggghhhh", "Extensão Exemplo")),
          List.of(new VsCodeExtensionInfo("publisher.extensao-exemplo", "Extensão Exemplo")),
          List.of(new MonitorInfo("DISPLAY1", true, 1920, 1080)),
          new NetworkInfo(List.of(new NetworkInterfaceInfo("Ethernet", "ethernet", true))),
          new ProxyInfo(false, null, null));

  static final ParticipationConnection CONNECTION =
      new ParticipationConnection(
          ExampleValues.CONNECTION,
          new ComputerRef(ExampleValues.COMPUTER, ExampleValues.HOSTNAME),
          "Windows 11 Pro 23H2",
          ExampleValues.REGISTRATION,
          false,
          ConnectionStatus.online,
          ExampleValues.at(ExampleValues.REQUESTED_AT),
          ExampleValues.at(ExampleValues.SERVER_TIME),
          42,
          null,
          INITIAL_STATE);

  @PostMapping("/api/v1/participations/{id}/connections/{connectionId}/authorize")
  @Operation(
      summary = "Autorizar a troca de computador",
      description =
          "Só o professor dono. A nova conexão entra na mesma participação, com histórico único"
              + " (RF-23, RN-22, T54). Rota Proposta; como o cliente novo pede a troca está em"
              + " aberto (Q-04).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Conexão autorizada.")
  @ApiResponse(responseCode = "404", description = "Participação ou conexão inexistente.")
  @ApiResponse(responseCode = "409", description = "A conexão não aguarda autorização.")
  ParticipationConnection authorizeConnection(
      @Parameter(description = "Id da participação.", example = ExampleValues.PARTICIPATION_ID)
          @PathVariable
          UUID id,
      @Parameter(description = "Id da nova conexão.", example = ExampleValues.CONNECTION_ID)
          @PathVariable
          UUID connectionId) {
    return CONNECTION;
  }
}
