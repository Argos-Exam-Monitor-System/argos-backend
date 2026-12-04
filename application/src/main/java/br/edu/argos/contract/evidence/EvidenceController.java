package br.edu.argos.contract.evidence;

import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo do conteúdo da evidência (T23) (SPEC-006). */
@RestController
@ExampleContract
@Tag(name = "Evidence")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class EvidenceController {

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
      content =
          @Content(
              mediaType = MediaType.IMAGE_JPEG_VALUE,
              schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "404", description = "Evidência inexistente.")
  @ApiResponse(
      responseCode = "409",
      description = "Proposta: a evidência ainda não foi recebida ou está inconsistente.")
  ResponseEntity<byte[]> getEvidenceContent(
      @Parameter(description = "Id da evidência.", example = ExampleValues.EVIDENCE_ID)
          @PathVariable
          UUID id) {
    return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(blankJpeg());
  }

  /** JPEG de 1×1 pixel, só para o exemplo. */
  static byte[] blankJpeg() {
    var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
    var output = new ByteArrayOutputStream();
    try {
      ImageIO.write(image, "jpg", output);
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
    return output.toByteArray();
  }
}
