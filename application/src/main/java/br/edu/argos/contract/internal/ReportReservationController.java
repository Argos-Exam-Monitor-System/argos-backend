package br.edu.argos.contract.internal;

import br.edu.argos.persistence.report.ReportGenerationReservations;
import br.edu.argos.persistence.report.ReportGenerationReservations.Completion;
import br.edu.argos.persistence.report.ReportGenerationReservations.Concluded;
import br.edu.argos.persistence.report.ReportGenerationReservations.Failed;
import br.edu.argos.persistence.report.ReportGenerationReservations.Finalization;
import br.edu.argos.persistence.report.ReportGenerationReservations.Granted;
import br.edu.argos.persistence.report.ReportGenerationReservations.Lease;
import br.edu.argos.persistence.report.ReportGenerationReservations.Occupied;
import br.edu.argos.persistence.report.ReportGenerationReservations.Pdf;
import br.edu.argos.persistence.report.ReportGenerationReservations.Ready;
import br.edu.argos.persistence.report.ReportGenerationReservations.Rejected;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service contract documented in docs/specs/reserva-geracao-relatorio.md. */
@Hidden
@RestController
@RequestMapping(ReportReservationController.BASE)
public class ReportReservationController {

  public static final String BASE = "/api/v1/internal/reports/{reportId}/generation-reservation";

  private static final Duration LEASE = Duration.ofMinutes(1);
  private static final String OBJECT_VERSION = "(?!null\\z)[^\\x00]+";
  private static final String NO_NUL = "[^\\x00]+";

  private final ReportGenerationReservations reservations;

  ReportReservationController(ReportGenerationReservations reservations) {
    this.reservations = reservations;
  }

  @PostMapping("/acquire")
  ResponseEntity<?> acquire(@PathVariable UUID reportId, @Valid @RequestBody AcquireBody body) {
    return switch (reservations.acquire(reportId, body.attemptId(), LEASE)) {
      case Granted granted ->
          ResponseEntity.ok(
              new AcquisitionBody(
                  "granted",
                  LeaseBody.of(granted.lease()),
                  finalization(granted.finalization()),
                  null));
      case Concluded concluded ->
          ResponseEntity.ok(
              new AcquisitionBody("concluded", null, null, completion(concluded.completion())));
      case Occupied occupied -> {
        var problem = conflict("reservation_occupied", "Outra tentativa detém a reserva.");
        problem.setProperty("expires_at", occupied.expiresAt());
        yield ResponseEntity.status(HttpStatus.CONFLICT)
            .header(HttpHeaders.RETRY_AFTER, "1")
            .body(problem);
      }
    };
  }

  @PostMapping("/renew")
  LeaseBody renew(@PathVariable UUID reportId, @Valid @RequestBody LeaseProof proof) {
    return LeaseBody.of(reservations.renew(reportId, proof.lease(), LEASE));
  }

  @PostMapping("/release")
  ResponseEntity<Void> release(@PathVariable UUID reportId, @Valid @RequestBody LeaseProof proof) {
    reservations.release(reportId, proof.lease());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/finalization")
  ProgressBody inspect(@PathVariable UUID reportId) {
    var progress = reservations.inspect(reportId);
    var finalization = finalization(progress.finalization());
    if (progress.completion() != null) {
      return new ProgressBody("concluded", finalization, completion(progress.completion()));
    }
    return new ProgressBody(
        finalization == null ? "not_started" : "finalizing", finalization, null);
  }

  @PostMapping("/finalization")
  FinalizationBody start(
      @PathVariable UUID reportId, @Valid @RequestBody StartFinalizationBody body) {
    return finalization(
        reservations.startFinalization(
            reportId,
            body.lease().lease(),
            body.temporaryKey(),
            body.temporaryVersion(),
            body.pdf().pdf()));
  }

  @PostMapping("/ready")
  CompletionBody ready(@PathVariable UUID reportId, @Valid @RequestBody ReadyBody body) {
    return completion(
        reservations.authorizeReady(
            reportId,
            body.lease().lease(),
            new Ready(body.finalizationId(), body.definitiveVersion(), body.pdf().pdf())));
  }

  @PostMapping("/failed")
  CompletionBody failed(@PathVariable UUID reportId, @Valid @RequestBody FailedBody body) {
    return completion(
        reservations.authorizeFailed(
            reportId, body.lease().lease(), body.deliveryCount(), body.error()));
  }

  @ExceptionHandler(Rejected.class)
  ProblemDetail rejected(Rejected error) {
    return switch (error.reason()) {
      case UNKNOWN_REPORT ->
          problem(
              HttpStatus.NOT_FOUND,
              "not-found",
              "unknown_report",
              "Pedido de relatório inexistente.");
      case INELIGIBLE -> conflict("report_ineligible", "O pedido não está elegível para geração.");
      case LOST -> conflict("reservation_lost", "A concessão expirou ou foi substituída.");
      case CONFLICT -> conflict("state_conflict", "A operação diverge do estado registrado.");
      case FINALIZATION_STARTED ->
          conflict("finalization_started", "A finalização registrada impede autorizar failed.");
      case NOT_LAST_DELIVERY ->
          conflict("not_last_delivery", "A autorização de failed exige a última entrega.");
    };
  }

  private static ProblemDetail conflict(String code, String detail) {
    return problem(HttpStatus.CONFLICT, "conflict", code, detail);
  }

  private static ProblemDetail problem(HttpStatus status, String type, String code, String detail) {
    var problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setType(URI.create("urn:argos:problem:" + type));
    problem.setProperty("code", code);
    return problem;
  }

  private static FinalizationBody finalization(Finalization value) {
    return value == null
        ? null
        : new FinalizationBody(
            value.id(), value.temporaryKey(), value.temporaryVersion(), PdfBody.of(value.pdf()));
  }

  private static CompletionBody completion(Completion value) {
    return switch (value.outcome()) {
      case Ready ready ->
          new CompletionBody(
              value.receipt(),
              "ready",
              ready.finalizationId(),
              ready.definitiveVersion(),
              PdfBody.of(ready.pdf()),
              null);
      case Failed failed ->
          new CompletionBody(value.receipt(), "failed", null, null, null, failed.error());
    };
  }

  record AcquireBody(@JsonProperty("attempt_id") @NotNull UUID attemptId) {}

  record LeaseProof(@NotNull UUID token, @NotNull @Positive Long version) {
    Lease lease() {
      return new Lease(token, version, null);
    }
  }

  record PdfBody(
      @JsonProperty("storage_key") @NotBlank @Size(max = 500) String storageKey,
      @NotNull @Pattern(regexp = "[0-9a-f]{64}") String sha256,
      @NotNull @Positive Long size,
      @NotNull @Positive Integer pages) {

    Pdf pdf() {
      return new Pdf(storageKey, sha256, size, pages);
    }

    static PdfBody of(Pdf pdf) {
      return new PdfBody(pdf.storageKey(), pdf.sha256(), pdf.size(), pdf.pages());
    }
  }

  record StartFinalizationBody(
      @NotNull @Valid LeaseProof lease,
      @JsonProperty("temporary_key") @NotBlank @Pattern(regexp = NO_NUL) String temporaryKey,
      @JsonProperty("temporary_version") @NotBlank @Pattern(regexp = OBJECT_VERSION)
          String temporaryVersion,
      @NotNull @Valid PdfBody pdf) {}

  record ReadyBody(
      @NotNull @Valid LeaseProof lease,
      @JsonProperty("finalization_id") @NotNull UUID finalizationId,
      @JsonProperty("definitive_version") @NotBlank @Pattern(regexp = OBJECT_VERSION)
          String definitiveVersion,
      @NotNull @Valid PdfBody pdf) {}

  record FailedBody(
      @NotNull @Valid LeaseProof lease,
      @JsonProperty("delivery_count") @NotNull @Min(0) Integer deliveryCount,
      @NotBlank @Pattern(regexp = NO_NUL) @Size(max = 500) String error) {}

  record LeaseBody(UUID token, long version, @JsonProperty("expires_at") OffsetDateTime expiresAt) {
    static LeaseBody of(Lease lease) {
      return new LeaseBody(lease.token(), lease.version(), lease.expiresAt());
    }
  }

  record AcquisitionBody(
      String state, LeaseBody lease, FinalizationBody finalization, CompletionBody completion) {}

  record ProgressBody(String state, FinalizationBody finalization, CompletionBody completion) {}

  record FinalizationBody(
      @JsonProperty("finalization_id") UUID finalizationId,
      @JsonProperty("temporary_key") String temporaryKey,
      @JsonProperty("temporary_version") String temporaryVersion,
      PdfBody pdf) {}

  record CompletionBody(
      UUID receipt,
      String status,
      @JsonProperty("finalization_id") UUID finalizationId,
      @JsonProperty("definitive_version") String definitiveVersion,
      PdfBody pdf,
      String error) {}
}
