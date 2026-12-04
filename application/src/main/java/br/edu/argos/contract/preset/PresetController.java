package br.edu.argos.contract.preset;

import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.BlacklistCategory;
import br.edu.argos.contract.common.ContractEnums.FreeItemType;
import br.edu.argos.contract.common.ContractEnums.PresetAuthorType;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.preset.PresetDtos.CatalogItemRef;
import br.edu.argos.contract.preset.PresetDtos.FreeItem;
import br.edu.argos.contract.preset.PresetDtos.Preset;
import br.edu.argos.contract.preset.PresetDtos.PresetItem;
import br.edu.argos.contract.preset.PresetDtos.PresetRequest;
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
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo dos presets (T12) (SPEC-006). */
@RestController
@ExampleContract
@RequestMapping("/api/v1/presets")
@Tag(name = "Presets")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class PresetController {

  static final Preset PRESET =
      new Preset(
          ExampleValues.PRESET,
          "Programação sem IA",
          PresetAuthorType.teacher,
          new UserRef(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME),
          null,
          List.of(
              new PresetItem(
                  ExampleValues.PRESET_ITEM,
                  new CatalogItemRef(
                      ExampleValues.CATALOG_ITEM,
                      "Programa de IA Exemplo",
                      BlacklistCategory.program),
                  null),
              new PresetItem(
                  ExampleValues.PRESET_FREE_ITEM,
                  null,
                  new FreeItem(FreeItemType.domain_url, "ia.exemplo.invalid"))),
          ExampleValues.at(ExampleValues.CREATED_AT),
          ExampleValues.at(ExampleValues.UPDATED_AT));

  static final Preset PRESET_COPY =
      new Preset(
          ExampleValues.PRESET_COPY,
          "Programação sem IA (cópia)",
          PresetAuthorType.teacher,
          new UserRef(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME),
          ExampleValues.PRESET,
          PRESET.items(),
          ExampleValues.at(ExampleValues.UPDATED_AT),
          null);

  @GetMapping
  @Operation(
      summary = "Listar os presets",
      description =
          "Presets de todos os autores, sem os excluídos. Qualquer professor ou coordenador usa"
              + " qualquer preset (RF-09).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Presets disponíveis.")
  List<Preset> listPresets() {
    return List.of(PRESET);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Criar um preset",
      description = "Itens do catálogo e itens livres (RF-08). O autor é o usuário do token.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "201",
      description = "Preset criado.",
      headers =
          @Header(
              name = "Location",
              description = "URL do preset (Proposta).",
              schema = @Schema(type = "string")))
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(responseCode = "422", description = "Proposta: item de catálogo inexistente.")
  Preset createPreset(@Valid @RequestBody PresetRequest request) {
    return PRESET;
  }

  @GetMapping("/{id}")
  @Operation(
      summary = "Consultar um preset",
      description = "Rota Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Preset.")
  @ApiResponse(responseCode = "404", description = "Preset inexistente ou excluído.")
  Preset getPreset(
      @Parameter(description = "Id do preset.", example = ExampleValues.PRESET_ID) @PathVariable
          UUID id) {
    return PRESET;
  }

  @PutMapping("/{id}")
  @Operation(
      summary = "Editar um preset",
      description =
          "No próprio preset, altera e devolve 200. No preset de outro autor, cria uma cópia do"
              + " usuário com a origem registrada e devolve 201 (RF-10, RN-20; 201: Proposta)."
              + " A edição não altera sessões já criadas (PD-08 do Plano v5.6).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Preset próprio alterado.")
  @ApiResponse(
      responseCode = "201",
      description = "Cópia criada a partir do preset de outro autor.",
      headers =
          @Header(
              name = "Location",
              description = "URL da cópia (Proposta).",
              schema = @Schema(type = "string")))
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(responseCode = "404", description = "Preset inexistente ou excluído.")
  @ApiResponse(responseCode = "422", description = "Proposta: item de catálogo inexistente.")
  Preset updatePreset(
      @Parameter(description = "Id do preset.", example = ExampleValues.PRESET_ID) @PathVariable
          UUID id,
      @Valid @RequestBody PresetRequest request) {
    return PRESET;
  }

  @PostMapping("/{id}/copy")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary = "Copiar um preset",
      description = "Cria uma cópia do usuário com a origem registrada (RN-20).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "201",
      description = "Cópia criada.",
      headers =
          @Header(
              name = "Location",
              description = "URL da cópia (Proposta).",
              schema = @Schema(type = "string")))
  @ApiResponse(responseCode = "404", description = "Preset inexistente ou excluído.")
  Preset copyPreset(
      @Parameter(description = "Id do preset.", example = ExampleValues.PRESET_ID) @PathVariable
          UUID id) {
    return PRESET_COPY;
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(
      summary = "Excluir um preset",
      description =
          "Exclusão lógica: o preset some das novas sessões, e as sessões que o usaram mantêm"
              + " as regras (PD-08 do Plano v5.6). Proposta: só o autor exclui, e o preset do"
              + " sistema não pode ser excluído.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "204", description = "Preset excluído logicamente.")
  @ApiResponse(responseCode = "404", description = "Preset inexistente ou já excluído.")
  void deletePreset(
      @Parameter(description = "Id do preset.", example = ExampleValues.PRESET_ID) @PathVariable
          UUID id) {
    // Exemplo sem regra: a exclusão lógica é da T12.
  }
}
