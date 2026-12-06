package br.edu.argos.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.monitoring.api.SessionEvents;
import br.edu.argos.monitoring.ports.EventQueryStore;
import java.util.List;
import java.util.Optional;

/**
 * Alerta de exemplo no mock de {@link WithoutDatabase}, na conexão da participação de exemplo da
 * sessão do professor A ({@link ExampleParticipations}), para a regra de dono do evento (SPEC-018,
 * seção 7.7). As regras da consulta e da marcação são verificadas com PostgreSQL em {@code
 * RealtimeApiIntegrationTest}.
 */
public final class ExampleEvents {

  private ExampleEvents() {}

  public static void stub(EventQueryStore store) {
    var alert =
        new SessionEvents.Details(
            ExampleValues.EVENT,
            ExampleValues.CONNECTION,
            SessionEvents.Origin.CLIENT,
            42L,
            "process_started",
            SessionEvents.Classification.ALERT,
            "Programa de IA Exemplo",
            2,
            "{\"name\":\"iaexemplo.exe\"}",
            ExampleValues.at(ExampleValues.OCCURRED_AT),
            ExampleValues.at(ExampleValues.RECEIVED_AT),
            false,
            null,
            null,
            null,
            null);
    lenient().when(store.find(ExampleValues.EVENT)).thenReturn(Optional.of(alert));
    lenient()
        .when(store.list(any(), any(), anyInt(), anyInt()))
        .thenReturn(new SessionEvents.Page(List.of(alert), 1));
    lenient().when(store.markReviewed(eq(ExampleValues.EVENT), any(), any())).thenReturn(true);
  }
}
