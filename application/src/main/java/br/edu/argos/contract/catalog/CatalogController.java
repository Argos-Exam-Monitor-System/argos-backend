package br.edu.argos.contract.catalog;

import br.edu.argos.contract.catalog.CatalogDtos.CatalogItem;
import br.edu.argos.contract.common.CommonDtos.RecognitionRules;
import br.edu.argos.contract.common.ContractEnums.BlacklistCategory;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo do catálogo (T12) (SPEC-006). */
@RestController
@ExampleContract
@Tag(name = "Catalog")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class CatalogController {

  static final List<CatalogItem> CATALOG =
      List.of(
          new CatalogItem(
              ExampleValues.CATALOG_ITEM,
              "Programa de IA Exemplo",
              BlacklistCategory.program,
              new RecognitionRules(
                  List.of("iaexemplo.exe"),
                  List.of("iaexemplo.exe"),
                  List.of("Fornecedor Exemplo"),
                  List.of("iaexemplo chat"),
                  null,
                  null,
                  null,
                  List.of("IA Exemplo"))),
          new CatalogItem(
              ExampleValues.SIGNAL_ITEM,
              "Monitor adicional",
              BlacklistCategory.general_signal,
              new RecognitionRules(null, null, null, null, null, null, null, null)));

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
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Itens ativos do catálogo.")
  List<CatalogItem> listCatalog() {
    return CATALOG;
  }
}
