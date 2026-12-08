package br.edu.argos.contract.evidence;

import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.evidence.api.EvidenceContent;
import br.edu.argos.evidence.api.EvidenceContent.Unavailable;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Download autorizado do JPEG da evidência (T23). */
@RestController
@Tag(name = "Evidence")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class EvidenceController {

  private final EvidenceContent content;

  EvidenceController(EvidenceContent content) {
    this.content = content;
  }

  @GetMapping(value = "/api/v1/evidence/{id}/content", produces = MediaType.IMAGE_JPEG_VALUE)
  @Operation(
      summary = "Obter o print da evidência",
      description =
          "A API lê o JPEG no MinIO e devolve o arquivo; a dashboard não acessa o MinIO (T23)."
              + " Só o professor dono da sessão e o coordenador (RF-43, RNF-13). A evidência é"
              + " elemento para análise humana, não comprovação de fraude (RN-14)."
              + "\n\n**Autenticação:** o token vai no header `Authorization: Bearer`, nunca na"
              + " URL, onde acabaria em logs e no histórico. Um `<img src>` não envia esse"
              + " header; a dashboard busca o JPEG com `fetch` e mostra a imagem a partir de um"
              + " blob (`URL.createObjectURL`) (revisão de 02/12).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "200",
      description = "Imagem JPEG de todos os monitores (RNF-28).",
      headers =
          @Header(
              name = "Cache-Control",
              description = "no-store",
              schema = @Schema(type = "string")),
      content =
          @Content(
              mediaType = MediaType.IMAGE_JPEG_VALUE,
              schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "404", description = "Evidência inexistente.")
  @ApiResponse(
      responseCode = "409",
      description = "O estado da evidência não permite abrir o JPEG.")
  @ApiResponse(responseCode = "500", description = "Objeto ausente ou corrompido no armazenamento.")
  @ApiResponse(
      responseCode = "503",
      description = "Armazenamento indisponível.",
      headers =
          @Header(
              name = "Retry-After",
              description = "10 segundos.",
              schema = @Schema(type = "integer")))
  ResponseEntity<byte[]> getEvidenceContent(
      @Parameter(description = "Id da evidência.", example = ExampleValues.EVIDENCE_ID)
          @PathVariable
          UUID id) {
    try {
      var bytes = content.read(id);
      return ResponseEntity.ok()
          .contentType(MediaType.IMAGE_JPEG)
          .contentLength(bytes.length)
          .cacheControl(CacheControl.noStore())
          .body(bytes);
    } catch (Unavailable failure) {
      var status =
          switch (failure.reason()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case NOT_AVAILABLE -> HttpStatus.CONFLICT;
            case CORRUPT -> HttpStatus.INTERNAL_SERVER_ERROR;
            case STORAGE_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
          };
      var response = new ErrorResponseException(status);
      if (status == HttpStatus.SERVICE_UNAVAILABLE) {
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, "10");
      }
      throw response;
    }
  }
}
