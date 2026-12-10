package br.edu.argos.presets.http.controllers;

import br.edu.argos.presets.domain.exceptions.PresetException;
import br.edu.argos.presets.http.dto.Examples;
import br.edu.argos.presets.http.dto.PresetDtos.Preset;
import br.edu.argos.presets.http.dto.PresetDtos.PresetAuthorFilter;
import br.edu.argos.presets.http.dto.PresetDtos.PresetRequest;
import br.edu.argos.presets.http.dto.SharedSchemas.Page;
import br.edu.argos.presets.http.mappers.PresetHttpMapper;
import br.edu.argos.presets.usecases.CopyPresetUseCase;
import br.edu.argos.presets.usecases.CreatePresetUseCase;
import br.edu.argos.presets.usecases.DeletePresetUseCase;
import br.edu.argos.presets.usecases.EditPresetUseCase;
import br.edu.argos.presets.usecases.GetPresetUseCase;
import br.edu.argos.presets.usecases.ListPresetsUseCase;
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
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Presets de blacklist compartilhados (T12; SPEC-010). */
@RestController
@RequestMapping(PresetController.BASE_PATH)
@Tag(name = "Presets")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class PresetController {

  static final String BASE_PATH = "/api/v1/presets";

  private final ListPresetsUseCase listPresets;
  private final GetPresetUseCase getPreset;
  private final CreatePresetUseCase createPreset;
  private final EditPresetUseCase editPreset;
  private final CopyPresetUseCase copyPreset;
  private final DeletePresetUseCase deletePreset;

  PresetController(
      ListPresetsUseCase listPresets,
      GetPresetUseCase getPreset,
      CreatePresetUseCase createPreset,
      EditPresetUseCase editPreset,
      CopyPresetUseCase copyPreset,
      DeletePresetUseCase deletePreset) {
    this.listPresets = listPresets;
    this.getPreset = getPreset;
    this.createPreset = createPreset;
    this.editPreset = editPreset;
    this.copyPreset = copyPreset;
    this.deletePreset = deletePreset;
  }

  @GetMapping
  @Operation(
      summary = "Listar os presets",
      description =
          "Página de presets de todos os autores, sem os excluídos, por nome. Qualquer professor"
              + " ou coordenador usa qualquer preset (RF-09). Os filtros se somam (SPEC-030).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Página de presets disponíveis.")
  @ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.")
  Page<Preset> listPresets(
      @Parameter(description = "Trecho do nome, sem diferenciar maiúsculas.")
          @RequestParam(required = false)
          @Size(max = 150)
          String q,
      @Parameter(description = "Autoria do preset.") @RequestParam(required = false)
          PresetAuthorFilter author,
      @Parameter(
              description = "Somente presets com este item do catálogo.",
              example = Examples.CATALOG_ITEM_ID)
          @RequestParam(name = "catalog_item_id", required = false)
          UUID catalogItemId,
      @Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0)
          int page,
      @Parameter(description = "Tamanho da página.")
          @RequestParam(defaultValue = "50")
          @Min(1)
          @Max(200)
          int size) {
    return PresetHttpMapper.toPage(
        listPresets.execute(q, PresetHttpMapper.toAuthorFilter(author), catalogItemId, page, size));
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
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
  ResponseEntity<Preset> createPreset(@Valid @RequestBody PresetRequest request) {
    var created = handle(() -> createPreset.execute(PresetHttpMapper.toDraft(request)));
    return created(PresetHttpMapper.toResponse(created));
  }

  @GetMapping("/{id}")
  @Operation(
      summary = "Consultar um preset",
      description = "Rota Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Preset.")
  @ApiResponse(responseCode = "404", description = "Preset inexistente ou excluído.")
  Preset getPreset(
      @Parameter(description = "Id do preset.", example = Examples.PRESET_ID) @PathVariable
          UUID id) {
    return PresetHttpMapper.toResponse(handle(() -> getPreset.execute(id)));
  }

  @PutMapping("/{id}")
  @Operation(
      summary = "Editar um preset",
      description =
          "No próprio preset, altera e devolve 200. No preset de outro autor, cria uma cópia do"
              + " usuário com a origem registrada e devolve 201 (RF-10, RN-20; 201: Proposta). A"
              + " cópia precisa de um nome diferente do original (SPEC-030)."
              + " A edição não altera sessões já criadas (PD-08 do Plano v5.6).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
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
  @ApiResponse(
      responseCode = "422",
      description =
          "Proposta: item de catálogo inexistente; ou cópia com o nome igual ao do original"
              + " (SPEC-030).")
  ResponseEntity<Preset> updatePreset(
      @Parameter(description = "Id do preset.", example = Examples.PRESET_ID) @PathVariable UUID id,
      @Valid @RequestBody PresetRequest request) {
    var result = handle(() -> editPreset.execute(id, PresetHttpMapper.toDraft(request)));
    var body = PresetHttpMapper.toResponse(result.details());
    return result.copied() ? created(body) : ResponseEntity.ok(body);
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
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
  ResponseEntity<Preset> copyPreset(
      @Parameter(description = "Id do preset.", example = Examples.PRESET_ID) @PathVariable
          UUID id) {
    return created(PresetHttpMapper.toResponse(handle(() -> copyPreset.execute(id))));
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "204", description = "Preset excluído logicamente.")
  @ApiResponse(responseCode = "404", description = "Preset inexistente ou já excluído.")
  void deletePreset(
      @Parameter(description = "Id do preset.", example = Examples.PRESET_ID) @PathVariable
          UUID id) {
    handle(
        () -> {
          deletePreset.execute(id);
          return null;
        });
  }

  private static ResponseEntity<Preset> created(Preset preset) {
    return ResponseEntity.created(URI.create(BASE_PATH + "/" + preset.id())).body(preset);
  }

  private static <T> T handle(Supplier<T> action) {
    try {
      return action.get();
    } catch (PresetException exception) {
      throw PresetProblems.translate(exception);
    }
  }
}
