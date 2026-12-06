package br.edu.argos.contract.report;

import br.edu.argos.contract.common.ContractEnums.ReportStatus;
import br.edu.argos.contract.common.ContractEnums.ReportType;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.report.ReportDtos.Report;
import br.edu.argos.contract.report.ReportDtos.ReportRequest;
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
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo dos relatórios (T27) (SPEC-006). */
@RestController
@ExampleContract
@Tag(name = "Reports")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class ReportController {

  static final Report PENDING =
      new Report(
          ExampleValues.REPORT,
          ExampleValues.SESSION,
          ExampleValues.PARTICIPATION,
          ReportType.individual,
          ReportStatus.pending,
          ExampleValues.TEACHER,
          ExampleValues.at(ExampleValues.REPORT_REQUESTED_AT),
          null,
          null,
          null,
          null,
          null);

  static final Report READY =
      new Report(
          ExampleValues.REPORT,
          ExampleValues.SESSION,
          ExampleValues.PARTICIPATION,
          ReportType.individual,
          ReportStatus.ready,
          ExampleValues.TEACHER,
          ExampleValues.at(ExampleValues.REPORT_REQUESTED_AT),
          ExampleValues.at(ExampleValues.REPORT_STARTED_AT),
          ExampleValues.at(ExampleValues.REPORT_GENERATED_AT),
          7,
          ExampleValues.REPORT_SHA256,
          null);

  @PostMapping("/api/v1/sessions/{id}/reports")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(
      summary = "Solicitar um relatório",
      description =
          "Responde na hora com o pedido `pending` e publica em `api.relatorios.gerar` (RF-47,"
              + " RNF-16, T27). Professor dono e coordenador em qualquer sessão (RF-45, RF-46)."
              + " Pode ser pedido de novo depois de uma falha.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "202",
      description = "Pedido registrado.",
      headers =
          @Header(
              name = "Location",
              description = "URL do relatório (Proposta).",
              schema = @Schema(type = "string")))
  @ApiResponse(responseCode = "400", description = "Corpo inválido ou individual sem participação.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(
      responseCode = "422",
      description = "Proposta: a participação não pertence à sessão.")
  Report requestReport(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody ReportRequest request) {
    return PENDING;
  }

  @GetMapping("/api/v1/sessions/{id}/reports")
  @Operation(
      summary = "Listar os relatórios da sessão",
      description = "Professor dono e coordenador. Rota Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Relatórios da sessão.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  List<Report> listReports(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    return List.of(READY);
  }

  @GetMapping("/api/v1/reports/{id}")
  @Operation(
      summary = "Consultar um relatório",
      description =
          "Estados `pending`, `processing`, `ready` e `failed` (CT-065). Professor dono e"
              + " coordenador; professor de outra sessão recebe 403.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Relatório.")
  @ApiResponse(responseCode = "404", description = "Relatório inexistente.")
  Report getReport(
      @Parameter(description = "Id do relatório.", example = ExampleValues.REPORT_ID) @PathVariable
          UUID id) {
    return READY;
  }

  @GetMapping(value = "/api/v1/reports/{id}/download", produces = MediaType.APPLICATION_PDF_VALUE)
  @Operation(
      summary = "Baixar o PDF do relatório",
      description =
          "A API lê o PDF no MinIO e devolve o arquivo; a dashboard não acessa o MinIO (T27)."
              + "\n\n**Autenticação:** o token vai no header `Authorization: Bearer`, nunca na"
              + " URL, onde acabaria em logs e no histórico. Um `<a href>` não envia esse"
              + " header; a dashboard busca o PDF com `fetch` e oferece o download a partir de"
              + " um blob (`URL.createObjectURL`) (revisão de 02/12).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "200",
      description = "PDF do relatório.",
      headers =
          @Header(
              name = "Content-Disposition",
              description = "Proposta: attachment; filename=\"relatorio-{id}.pdf\".",
              schema = @Schema(type = "string")),
      content =
          @Content(
              mediaType = MediaType.APPLICATION_PDF_VALUE,
              schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "404", description = "Relatório inexistente.")
  @ApiResponse(responseCode = "409", description = "Proposta: o relatório não está `ready`.")
  ResponseEntity<byte[]> downloadReport(
      @Parameter(description = "Id do relatório.", example = ExampleValues.REPORT_ID) @PathVariable
          UUID id) {
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"relatorio-" + ExampleValues.REPORT_ID + ".pdf\"")
        .body(blankPdf());
  }

  /** PDF de uma página em branco, só para o exemplo. */
  static byte[] blankPdf() {
    var objects =
        List.of(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>");
    var pdf = new StringBuilder("%PDF-1.4\n");
    var offsets = new ArrayList<Integer>();
    for (var index = 0; index < objects.size(); index++) {
      offsets.add(pdf.length());
      pdf.append(index + 1).append(" 0 obj\n").append(objects.get(index)).append("\nendobj\n");
    }
    var xref = pdf.length();
    pdf.append("xref\n0 ").append(objects.size() + 1).append("\n0000000000 65535 f \n");
    offsets.forEach(offset -> pdf.append(String.format("%010d 00000 n ", offset)).append('\n'));
    pdf.append("trailer\n<< /Size ")
        .append(objects.size() + 1)
        .append(" /Root 1 0 R >>\nstartxref\n")
        .append(xref)
        .append("\n%%EOF\n");
    return pdf.toString().getBytes(StandardCharsets.US_ASCII);
  }
}
