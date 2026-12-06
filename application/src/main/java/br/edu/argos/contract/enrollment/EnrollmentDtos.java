package br.edu.argos.contract.enrollment;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Situação inicial do ambiente usada pelo exemplo da troca de computador (T54). Igual à do módulo
 * {@code participation} (SPEC-013), para que o schema publicado seja o mesmo.
 */
public final class EnrollmentDtos {

  private EnrollmentDtos() {}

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
}
