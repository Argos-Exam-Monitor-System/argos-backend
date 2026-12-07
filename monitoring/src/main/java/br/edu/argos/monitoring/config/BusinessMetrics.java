package br.edu.argos.monitoring.config;

import br.edu.argos.monitoring.api.AlertaGerado;
import br.edu.argos.monitoring.api.RegistroGravado;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Contadores operacionais, sem tags ou armazenamento; acompanham o commit da gravação. */
@Component
public class BusinessMetrics {

  private final Counter accepted;
  private final Counter alerts;
  private final Counter rejected;

  public BusinessMetrics(MeterRegistry registry) {
    accepted = registry.counter("argos.events.accepted");
    alerts = registry.counter("argos.alerts.generated");
    rejected = registry.counter("argos.batches.rejected");
  }

  @EventListener
  public void on(AlertaGerado event) {
    afterCommit(
        () -> {
          alerts.increment();
          if (event.origin() == AlertaGerado.Origin.CLIENT) {
            accepted.increment();
          }
        });
  }

  @EventListener
  public void on(RegistroGravado event) {
    if (event.origin() == AlertaGerado.Origin.CLIENT) {
      afterCommit(accepted::increment);
    }
  }

  public void batchRejected() {
    rejected.increment();
  }

  private static void afterCommit(Runnable action) {
    // Os publicadores existentes só emitem para INSERT novo na transação do domínio.
    // Não usar @ApplicationModuleListener: métrica não deve criar publicações persistentes.
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              action.run();
            }
          });
    }
  }
}
