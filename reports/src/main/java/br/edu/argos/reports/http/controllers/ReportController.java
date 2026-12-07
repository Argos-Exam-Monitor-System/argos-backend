package br.edu.argos.reports.http.controllers;

import br.edu.argos.reports.http.dto.Examples;
import br.edu.argos.reports.http.dto.ReportDtos.Report;
import br.edu.argos.reports.http.dto.ReportDtos.ReportRequest;
import br.edu.argos.reports.http.mappers.ReportHttpMapper;
import br.edu.argos.reports.usecases.DownloadReportUseCase;
import br.edu.argos.reports.usecases.GetReportUseCase;
import br.edu.argos.reports.usecases.ListReportsUseCase;
import br.edu.argos.reports.usecases.RequestReportUseCase;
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
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Relatórios da sessão (RF-45, RF-46, RF-47; SPEC-022). A permissão por papel e por dono da sessão
 * é aplicada antes, pela matriz da SPEC-007.
 */
@RestController
@Tag(name = "Reports")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class ReportController {

  private final RequestReportUseCase request;
  private final ListReportsUseCase list;
  private final GetReportUseCase get;
  private final DownloadReportUseCase download;

  ReportController(
      RequestReportUseCase request,
      ListReportsUseCase list,
      GetReportUseCase get,
      DownloadReportUseCase download) {
    this.request = request;
    this.list = list;
    this.get = get;
    this.download = download;
  }

  @PostMapping("/api/v1/sessions/{id}/reports")
  @Operation(
      summary = "Solicitar um relatório",
      description =
          "Responde na hora com o pedido `pending` e publica em `api.relatorios.gerar` (RF-47,"
              + " RNF-16, T27). Professor dono e coordenador em qualquer sessão (RF-45, RF-46)."
              + " Cada pedido cria um relatório novo, em qualquer estado da sessão; pode ser"
              + " pedido de novo depois de uma falha.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "202",
      description = "Pedido registrado.",
      headers =
          @Header(
              name = "Location",
              description = "URL do relatório.",
              schema = @Schema(type = "string")))
  @ApiResponse(
      responseCode = "400",
      description =
          "Corpo inválido, individual sem participação ou geral com participação (DER-011).")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  @ApiResponse(responseCode = "422", description = "A participação não pertence à sessão.")
  ResponseEntity<Report> requestReport(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody ReportRequest body) {
    var report =
        ReportProblems.handle(
            () -> request.execute(id, ReportHttpMapper.type(body.type()), body.participationId()));
    return ResponseEntity.status(HttpStatus.ACCEPTED)
        .location(URI.create("/api/v1/reports/" + report.id()))
        .body(ReportHttpMapper.toDto(report));
  }

  @GetMapping("/api/v1/sessions/{id}/reports")
  @Operation(
      summary = "Listar os relatórios da sessão",
      description =
          "Todos os relatórios da sessão, do pedido mais novo para o mais antigo. Professor dono e"
              + " coordenador.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Relatórios da sessão.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  List<Report> listReports(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id) {
    return ReportProblems.handle(() -> list.execute(id)).stream()
        .map(ReportHttpMapper::toDto)
        .toList();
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Relatório.")
  @ApiResponse(responseCode = "404", description = "Relatório inexistente.")
  Report getReport(
      @Parameter(description = "Id do relatório.", example = Examples.REPORT_ID) @PathVariable
          UUID id) {
    return ReportHttpMapper.toDto(ReportProblems.handle(() -> get.execute(id)));
  }

  @GetMapping(value = "/api/v1/reports/{id}/download", produces = MediaType.APPLICATION_PDF_VALUE)
  @Operation(
      summary = "Baixar o PDF do relatório",
      description =
          "A API lê o PDF no MinIO, confere o SHA-256 e devolve o arquivo; a dashboard não"
              + " acessa o MinIO (T27)."
              + "\n\n**Autenticação:** o token vai no header `Authorization: Bearer`, nunca na"
              + " URL, onde acabaria em logs e no histórico. Um `<a href>` não envia esse"
              + " header; a dashboard busca o PDF com `fetch` e oferece o download a partir de"
              + " um blob (`URL.createObjectURL`) (revisão de 02/12).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "200",
      description = "PDF do relatório.",
      headers =
          @Header(
              name = "Content-Disposition",
              description = "attachment; filename=\"relatorio-{id}.pdf\".",
              schema = @Schema(type = "string")),
      content =
          @Content(
              mediaType = MediaType.APPLICATION_PDF_VALUE,
              schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "404", description = "Relatório inexistente.")
  @ApiResponse(responseCode = "409", description = "O relatório não está `ready`.")
  @ApiResponse(
      responseCode = "503",
      description = "Armazenamento indisponível; tente de novo depois do `Retry-After`.")
  ResponseEntity<byte[]> downloadReport(
      @Parameter(description = "Id do relatório.", example = Examples.REPORT_ID) @PathVariable
          UUID id) {
    var pdf = ReportProblems.handle(() -> download.execute(id));
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .contentLength(pdf.length)
        .cacheControl(CacheControl.noStore())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename("relatorio-" + id + ".pdf").build().toString())
        .body(pdf);
  }
}
