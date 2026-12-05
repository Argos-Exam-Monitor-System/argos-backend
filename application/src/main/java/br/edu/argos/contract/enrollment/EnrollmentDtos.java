package br.edu.argos.contract.enrollment;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** DTOs do ingresso do participante (T14). */
public final class EnrollmentDtos {

  private EnrollmentDtos() {}

  @Schema(description = "Pedido de ingresso. A identidade do participante vem do JWT (RF-04).")
  public record EnrollmentRequest(
      @Schema(
              description = "Código de ingresso informado pelo professor.",
              example = ExampleValues.ACCESS_CODE)
          @NotBlank
          @Size(max = 32)
          String code,
      @JsonProperty("notice_accepted_at")
          @Schema(
              description = "Data e hora do aceite do aviso de monitoramento (RF-17, RN-21).",
              example = ExampleValues.NOTICE_ACCEPTED_AT)
          @NotNull
          Instant noticeAcceptedAt,
      @JsonProperty("computer_id_hash")
          @Schema(
              description =
                  "Hash do identificador do computador (RF-06). Proposta: SHA-256 em hex de um"
                      + " identificador da máquina escolhido pelo cliente.",
              example = ExampleValues.COMPUTER_ID_HASH)
          @NotBlank
          @Size(max = 100)
          String computerIdHash,
      @Schema(description = "Nome do host.", example = ExampleValues.HOSTNAME)
          @NotBlank
          @Size(max = 100)
          String hostname,
      @JsonProperty("windows_user")
          @Schema(
              description =
                  "Usuário do Windows. A divergência com a matrícula do SUAP vira alerta"
                      + " gerado pelo servidor (RF-05, RN-05A).",
              example = ExampleValues.REGISTRATION)
          @NotBlank
          @Size(max = 100)
          String windowsUser,
      @Schema(description = "Sistema operacional.", example = "Windows 11 Pro 23H2")
          @NotBlank
          @Size(max = 50)
          String os,
      @JsonProperty("initial_state")
          @Schema(description = "Situação inicial do ambiente (RF-19).")
          @NotNull
          @Valid
          InitialState initialState) {}

  @Schema(
      description =
          "Situação inicial do ambiente no pedido de ingresso (RF-19). Estrutura interna:"
              + " Proposta.")
  public record InitialState(
      @Schema(description = "Programas abertos.") @NotNull List<@Valid ProgramInfo> programs,
      @JsonProperty("browser_extensions")
          @Schema(description = "Extensões instaladas nos navegadores.")
          @NotNull
          List<@Valid BrowserExtensionInfo> browserExtensions,
      @JsonProperty("vscode_extensions")
          @Schema(description = "Extensões instaladas no VS Code.")
          @NotNull
          List<@Valid VsCodeExtensionInfo> vscodeExtensions,
      @Schema(description = "Monitores conectados.") @NotNull List<@Valid MonitorInfo> monitors,
      @Schema(description = "Configuração de rede.") @NotNull @Valid NetworkInfo network,
      @Schema(description = "Configuração de proxy.") @NotNull @Valid ProxyInfo proxy) {

    public InitialState {
      browserExtensions =
          browserExtensions == null
              ? null
              : Collections.unmodifiableList(new ArrayList<>(browserExtensions));
      monitors = monitors == null ? null : Collections.unmodifiableList(new ArrayList<>(monitors));
      programs = programs == null ? null : Collections.unmodifiableList(new ArrayList<>(programs));
      vscodeExtensions =
          vscodeExtensions == null
              ? null
              : Collections.unmodifiableList(new ArrayList<>(vscodeExtensions));
    }
  }

  @Schema(description = "Programa aberto no computador.")
  public record ProgramInfo(
      @Schema(description = "Nome do processo.", example = "Code.exe") @NotBlank String name,
      @Schema(
              description = "Caminho do executável.",
              example = "C:\\Program Files\\Microsoft VS Code\\Code.exe")
          String path,
      @JsonProperty("original_name")
          @Schema(description = "Nome original do executável.", example = "Code.exe")
          String originalName,
      @Schema(description = "Assinante digital.", example = "Microsoft Corporation")
          String signer) {}

  @Schema(description = "Extensão de navegador.")
  public record BrowserExtensionInfo(
      @Schema(description = "Navegador.", example = "chrome") @NotBlank String browser,
      @Schema(
              description = "Identificador da extensão.",
              example = "aaaabbbbccccddddeeeeffffgggghhhh")
          @NotBlank
          String id,
      @Schema(description = "Nome da extensão.", example = "Extensão Exemplo") String name) {}

  @Schema(description = "Extensão do VS Code.")
  public record VsCodeExtensionInfo(
      @Schema(description = "Identificador da extensão.", example = "publisher.extensao-exemplo")
          @NotBlank
          String id,
      @Schema(description = "Nome da extensão.", example = "Extensão Exemplo") String name) {}

  @Schema(description = "Monitor conectado.")
  public record MonitorInfo(
      @Schema(description = "Identificador do monitor.", example = "DISPLAY1") @NotBlank String id,
      @Schema(description = "Monitor principal.", example = "true") boolean primary,
      @Schema(description = "Largura em pixels.", example = "1920") int width,
      @Schema(description = "Altura em pixels.", example = "1080") int height) {}

  @Schema(description = "Configuração de rede.")
  public record NetworkInfo(
      @Schema(description = "Interfaces de rede.") @NotNull
          List<@Valid NetworkInterfaceInfo> interfaces) {

    public NetworkInfo {
      interfaces =
          interfaces == null ? null : Collections.unmodifiableList(new ArrayList<>(interfaces));
    }
  }

  @Schema(description = "Interface de rede.")
  public record NetworkInterfaceInfo(
      @Schema(description = "Nome da interface.", example = "Ethernet") @NotBlank String name,
      @Schema(description = "Tipo da interface.", example = "ethernet") @NotBlank String type,
      @Schema(description = "Interface conectada.", example = "true") boolean connected) {}

  @Schema(description = "Configuração de proxy.")
  public record ProxyInfo(
      @Schema(description = "Proxy ativo.", example = "false") boolean enabled,
      @Schema(
              description = "Servidor de proxy, quando houver.",
              example = "proxy.exemplo.invalid:3128")
          String server,
      @JsonProperty("auto_config_url")
          @Schema(
              description = "URL de configuração automática, quando houver.",
              example = "http://proxy.exemplo.invalid/proxy.pac")
          String autoConfigUrl) {}

  @Schema(description = "Pedido de ingresso registrado.")
  public record EnrollmentResponse(
      @JsonProperty("participation_id")
          @Schema(
              description = "Participação criada ou reaberta (PD-09 do Plano v5.6).",
              example = ExampleValues.PARTICIPATION_ID,
              requiredMode = REQUIRED)
          UUID participationId,
      @JsonProperty("connection_id")
          @Schema(
              description = "Conexão deste computador; usada no heartbeat e no envio de eventos.",
              example = ExampleValues.CONNECTION_ID,
              requiredMode = REQUIRED)
          UUID connectionId,
      @Schema(description = "Estado da participação.", example = "pending", requiredMode = REQUIRED)
          ParticipationStatus status) {}
}
