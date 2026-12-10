package br.edu.argos.support;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.evidence.api.ReportEvidenceReader;
import br.edu.argos.monitoring.api.ReportEventReader;
import br.edu.argos.monitoring.ports.ClientEventStore;
import br.edu.argos.monitoring.ports.EventBatchPublisher;
import br.edu.argos.monitoring.ports.EventQueryStore;
import br.edu.argos.monitoring.ports.ServerEventStore;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.persistence.report.ReportGenerationReservations;
import br.edu.argos.presets.ports.CatalogStore;
import br.edu.argos.presets.ports.PresetStore;
import br.edu.argos.sessions.ports.SessionStore;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Contexto do profile {@code test}, que sobe sem datasource e sem EntityManager (SPEC-009). As
 * portas que dependem do banco viram mocks, para que o contexto HTTP suba; sem configuração, elas
 * respondem vazio. O comportamento real dessas portas é verificado com PostgreSQL via
 * Testcontainers (SPEC-010 e SPEC-011, {@code PresetsApiIntegrationTest} e {@code
 * SessionsApiIntegrationTest} e SPEC-013, {@code ParticipationApiIntegrationTest}). A publicação do
 * lote de eventos também vira mock, porque o profile não tem RabbitMQ (SPEC-015, Q-13; o
 * comportamento real fica em {@code EventBatchApiIntegrationTest}). Cada tarefa que criar uma porta
 * com banco ou com broker a acrescenta aqui. A T52 substitui também o repositório interno de
 * auditoria, conforme B3; sua persistência real é exercitada por AuditIntegrationTest. A T27 troca
 * o banco, a fila e o MinIO dos relatórios (SPEC-022, Q-14; comportamento real em {@code
 * ReportsApiIntegrationTest}).
 */
@Documented
@Inherited
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@TestPropertySource(
    properties = "management.endpoint.health.group.readiness.include=readinessState")
@MockitoBean(
    types = {
      UserDirectory.class,
      PresetStore.class,
      CatalogStore.class,
      SessionStore.class,
      ParticipationStore.class,
      ServerEventStore.class,
      ClientEventStore.class,
      EventBatchPublisher.class,
      ReportGenerationReservations.class,
      ReportEventReader.class,
      EventQueryStore.class,
      ReportEvidenceReader.class,
      br.edu.argos.evidence.ports.EvidenceStore.class,
      br.edu.argos.evidence.ports.EvidenceFiles.class,
      br.edu.argos.monitoring.api.EvidenceEventDirectory.class,
      br.edu.argos.reports.ports.ReportStore.class,
      br.edu.argos.reports.ports.ReportQueue.class,
      br.edu.argos.reports.ports.ReportFiles.class,
      br.edu.argos.reports.ports.GenerationReceipts.class,
      br.edu.argos.audit.persistence.AuditRepository.class
    })
public @interface WithoutDatabase {}
