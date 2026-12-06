package br.edu.argos.persistence.report;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Persists generation coordination without advancing the public report status. */
@Repository
public class ReportGenerationReservations {

  private final JdbcOperations jdbc;
  private final TransactionTemplate transactions;

  public ReportGenerationReservations(
      JdbcOperations jdbc, PlatformTransactionManager transactionManager) {
    this.jdbc = jdbc;
    this.transactions = new TransactionTemplate(transactionManager);
    transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    transactions.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
  }

  public Acquisition acquire(UUID reportId, UUID attemptId, Duration leaseDuration) {
    Objects.requireNonNull(attemptId);
    var duration = leaseDuration(leaseDuration);
    return locked(
        reportId,
        locked -> {
          var row = locked.reservation();
          if (row != null && row.completion() != null) {
            return new Concluded(row.completion());
          }
          locked.requireEligible();
          if (row != null && row.lease().expiresAt().isAfter(locked.now())) {
            return row.attemptId().equals(attemptId)
                ? new Granted(row.lease(), row.finalization())
                : new Occupied(row.lease().expiresAt());
          }
          var lease =
              new Lease(
                  UUID.randomUUID(),
                  row == null ? 1L : Math.incrementExact(row.lease().version()),
                  locked.now().plus(duration));
          jdbc.update(
              """
              INSERT INTO reservas_geracao_relatorio (report_id, tentativa_id, token, versao, expira_em)
              VALUES (?, ?, ?, ?, ?)
              ON CONFLICT (report_id) DO UPDATE SET tentativa_id = excluded.tentativa_id,
                  token = excluded.token, versao = excluded.versao, expira_em = excluded.expira_em
              """,
              reportId,
              attemptId,
              lease.token(),
              lease.version(),
              lease.expiresAt());
          return new Granted(lease, row == null ? null : row.finalization());
        });
  }

  public Lease renew(UUID reportId, Lease lease, Duration leaseDuration) {
    var duration = leaseDuration(leaseDuration);
    return locked(
        reportId,
        locked -> {
          locked.requireActive(lease);
          var renewUntil = locked.now().plus(duration);
          var current = locked.reservation().lease();
          if (renewUntil.isBefore(current.expiresAt())) {
            renewUntil = current.expiresAt();
          }
          setExpiration(reportId, renewUntil);
          return new Lease(current.token(), current.version(), renewUntil);
        });
  }

  public void release(UUID reportId, Lease lease) {
    locked(
        reportId,
        locked -> {
          locked.requireActive(lease);
          setExpiration(reportId, locked.now());
          return null;
        });
  }

  public Progress inspect(UUID reportId) {
    return locked(
        reportId,
        locked -> {
          var row = locked.reservation();
          return row == null
              ? new Progress(null, null)
              : new Progress(row.finalization(), row.completion());
        });
  }

  public Finalization startFinalization(
      UUID reportId, Lease lease, String temporaryKey, String temporaryVersion, Pdf pdf) {
    requireText(temporaryKey);
    requireVersion(temporaryVersion);
    Objects.requireNonNull(pdf);
    return locked(
        reportId,
        locked -> {
          locked.requireActive(lease);
          if (!pdf.storageKey()
              .equals("relatorios/" + locked.report().sessionId() + "/" + reportId + ".pdf")) {
            throw new Rejected(Reason.CONFLICT);
          }
          var existing = locked.reservation().finalization();
          if (existing != null) {
            var repeated = new Finalization(existing.id(), temporaryKey, temporaryVersion, pdf);
            if (!existing.equals(repeated)) {
              throw new Rejected(Reason.CONFLICT);
            }
            return existing;
          }
          var id = UUID.randomUUID();
          jdbc.update(
              """
              UPDATE reservas_geracao_relatorio
              SET finalizacao_id = ?, chave_temporaria = ?, versao_temporaria = ?,
                  chave_definitiva = ?, sha256 = ?, tamanho = ?, paginas = ?
              WHERE report_id = ?
              """,
              id,
              temporaryKey,
              temporaryVersion,
              pdf.storageKey(),
              pdf.sha256(),
              pdf.size(),
              pdf.pages(),
              reportId);
          return new Finalization(id, temporaryKey, temporaryVersion, pdf);
        });
  }

  public Completion authorizeReady(UUID reportId, Lease lease, Ready ready) {
    Objects.requireNonNull(ready);
    return authorize(reportId, lease, ready);
  }

  /** The caller reports a generation failure and supplies the zero-based delivery count. */
  public Completion authorizeFailed(UUID reportId, Lease lease, int deliveryCount, String error) {
    if (deliveryCount < 2) {
      throw new Rejected(Reason.NOT_LAST_DELIVERY);
    }
    return authorize(reportId, lease, new Failed(error));
  }

  private Completion authorize(UUID reportId, Lease lease, Outcome outcome) {
    return locked(
        reportId,
        locked -> {
          var row = locked.reservation();
          if (row != null && row.completion() != null) {
            // A lost response may be retried with the original token even after expiration.
            if (!row.owns(lease)) {
              throw new Rejected(Reason.LOST);
            }
            if (!row.completion().outcome().equals(outcome)) {
              throw new Rejected(Reason.CONFLICT);
            }
            return row.completion();
          }
          row = locked.requireActive(lease);
          var finalization = row.finalization();
          String definitiveVersion = null;
          String error = null;
          switch (outcome) {
            case Ready ready -> {
              if (finalization == null
                  || !finalization.id().equals(ready.finalizationId())
                  || !finalization.pdf().equals(ready.pdf())) {
                throw new Rejected(Reason.CONFLICT);
              }
              definitiveVersion = ready.definitiveVersion();
            }
            case Failed failed -> {
              if (finalization != null) {
                throw new Rejected(Reason.FINALIZATION_STARTED);
              }
              error = failed.error();
            }
          }
          var receipt = UUID.randomUUID();
          jdbc.update(
              """
              UPDATE reservas_geracao_relatorio SET recibo = ?, versao_definitiva = ?, erro = ?
              WHERE report_id = ?
              """,
              receipt,
              definitiveVersion,
              error,
              reportId);
          return new Completion(receipt, outcome);
        });
  }

  private void setExpiration(UUID reportId, OffsetDateTime expiration) {
    jdbc.update(
        "UPDATE reservas_geracao_relatorio SET expira_em = ? WHERE report_id = ?",
        expiration,
        reportId);
  }

  private <T> T locked(UUID reportId, Function<LockedReport, T> operation) {
    Objects.requireNonNull(reportId);
    return transactions.execute(
        status -> {
          // Lock the parent even before the reservation exists. All operations take this lock.
          var reports =
              jdbc.query(
                  "SELECT sessao_id, status_geracao::text FROM relatorios WHERE id = ? FOR UPDATE",
                  (rs, index) -> new Report(rs.getObject(1, UUID.class), rs.getString(2)),
                  reportId);
          if (reports.isEmpty()) {
            throw new Rejected(Reason.UNKNOWN_REPORT);
          }
          var rows =
              jdbc.query(
                  "SELECT * FROM reservas_geracao_relatorio WHERE report_id = ?",
                  (rs, index) -> readReservation(rs),
                  reportId);
          // clock_timestamp advances while the transaction is waiting for the parent lock.
          var now =
              jdbc.queryForObject(
                  "SELECT clock_timestamp()", (rs, index) -> rs.getObject(1, OffsetDateTime.class));
          return operation.apply(
              new LockedReport(reports.getFirst(), rows.isEmpty() ? null : rows.getFirst(), now));
        });
  }

  private static Reservation readReservation(ResultSet rs) throws SQLException {
    var lease =
        new Lease(
            rs.getObject("token", UUID.class),
            rs.getLong("versao"),
            rs.getObject("expira_em", OffsetDateTime.class));
    var finalizationId = rs.getObject("finalizacao_id", UUID.class);
    Finalization finalization = null;
    if (finalizationId != null) {
      var pdf =
          new Pdf(
              rs.getString("chave_definitiva"),
              rs.getString("sha256"),
              rs.getLong("tamanho"),
              rs.getInt("paginas"));
      finalization =
          new Finalization(
              finalizationId,
              rs.getString("chave_temporaria"),
              rs.getString("versao_temporaria"),
              pdf);
    }
    var receipt = rs.getObject("recibo", UUID.class);
    Completion completion = null;
    if (receipt != null) {
      Outcome outcome =
          finalization == null
              ? new Failed(rs.getString("erro"))
              : new Ready(finalization.id(), rs.getString("versao_definitiva"), finalization.pdf());
      completion = new Completion(receipt, outcome);
    }
    return new Reservation(
        rs.getObject("tentativa_id", UUID.class), lease, finalization, completion);
  }

  private static Duration leaseDuration(Duration duration) {
    var precision = duration.truncatedTo(ChronoUnit.MICROS);
    if (precision.isNegative() || precision.isZero()) {
      throw new IllegalArgumentException("Lease duration must be positive at database precision");
    }
    return precision;
  }

  private static void requireText(String text) {
    if (text == null || text.isBlank()) {
      throw new IllegalArgumentException("Required text is missing");
    }
  }

  private static void requireVersion(String version) {
    requireText(version);
    if ("null".equals(version)) {
      throw new IllegalArgumentException("An immutable object version is required");
    }
  }

  public sealed interface Acquisition permits Granted, Occupied, Concluded {}

  public record Granted(Lease lease, Finalization finalization) implements Acquisition {}

  public record Occupied(OffsetDateTime expiresAt) implements Acquisition {}

  public record Concluded(Completion completion) implements Acquisition {}

  public record Progress(Finalization finalization, Completion completion) {}

  public record Lease(UUID token, long version, OffsetDateTime expiresAt) {}

  public record Pdf(String storageKey, String sha256, long size, int pages) {
    public Pdf {
      requireText(storageKey);
      if (sha256 == null || !sha256.matches("[0-9a-f]{64}") || size <= 0 || pages <= 0) {
        throw new IllegalArgumentException("Invalid PDF metadata");
      }
    }
  }

  public record Finalization(UUID id, String temporaryKey, String temporaryVersion, Pdf pdf) {}

  public sealed interface Outcome permits Ready, Failed {}

  public record Ready(UUID finalizationId, String definitiveVersion, Pdf pdf) implements Outcome {
    public Ready {
      Objects.requireNonNull(finalizationId);
      requireVersion(definitiveVersion);
      Objects.requireNonNull(pdf);
    }
  }

  public record Failed(String error) implements Outcome {
    public Failed {
      requireText(error);
      if (error.length() > 500) {
        throw new IllegalArgumentException("Report error exceeds 500 characters");
      }
    }
  }

  public record Completion(UUID receipt, Outcome outcome) {}

  public enum Reason {
    UNKNOWN_REPORT,
    INELIGIBLE,
    LOST,
    CONFLICT,
    FINALIZATION_STARTED,
    NOT_LAST_DELIVERY
  }

  public static final class Rejected extends RuntimeException {
    private final Reason reason;

    private Rejected(Reason reason) {
      super(reason.name());
      this.reason = reason;
    }

    public Reason reason() {
      return reason;
    }
  }

  private record Report(UUID sessionId, String status) {}

  private record Reservation(
      UUID attemptId, Lease lease, Finalization finalization, Completion completion) {
    boolean owns(Lease candidate) {
      return candidate != null
          && lease.token().equals(candidate.token())
          && lease.version() == candidate.version();
    }
  }

  private record LockedReport(Report report, Reservation reservation, OffsetDateTime now) {
    void requireEligible() {
      if (!"pendente".equals(report.status()) && !"processando".equals(report.status())) {
        throw new Rejected(Reason.INELIGIBLE);
      }
    }

    Reservation requireActive(Lease lease) {
      if (reservation == null
          || !reservation.owns(lease)
          || !reservation.lease().expiresAt().isAfter(now)) {
        throw new Rejected(Reason.LOST);
      }
      if (reservation.completion() != null) {
        throw new Rejected(Reason.CONFLICT);
      }
      requireEligible();
      return reservation;
    }
  }
}
