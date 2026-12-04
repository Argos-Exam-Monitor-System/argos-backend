package br.edu.argos.presets.http.controllers;

import br.edu.argos.presets.http.dto.CatalogDtos.CatalogItem;
import br.edu.argos.presets.http.mappers.PresetHttpMapper;
import br.edu.argos.presets.usecases.ListCatalogUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Catálogo de itens de blacklist (T12; SPEC-010). */
@RestController
@Tag(name = "Catalog")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class CatalogController {

  private final ListCatalogUseCase listCatalog;

  CatalogController(ListCatalogUseCase listCatalog) {
    this.listCatalog = listCatalog;
  }

  @GetMapping("/api/v1/catalog")
  @Operation(
      summary = "Listar o catálogo de itens de blacklist",
      description =
          "Programas, sites, extensões e sinais gerais, carregados por migração (T12). Os sinais"
              + " gerais estão sempre ativos na blacklist da sessão (RN-19).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Itens ativos do catálogo.")
  List<CatalogItem> listCatalog() {
    return listCatalog.execute().stream().map(PresetHttpMapper::toResponse).toList();
  }
}
