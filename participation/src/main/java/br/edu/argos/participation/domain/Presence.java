package br.edu.argos.participation.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Regra dos 15 segundos sem heartbeat (RNF-31; SPEC-014, seção 7.6, Q-14). A contagem parte do mais
 * recente entre o último sinal da conexão, o início da sessão e a aprovação, para que nenhum alerta
 * fique datado antes de o monitoramento começar.
 */
public final class Presence {

  /** Limite sem heartbeat (RNF-31). */
  public static final Duration LIMIT = Duration.ofSeconds(15);

  private Presence() {}

  /** Instante a partir do qual a contagem corre. */
  public static Instant reference(
      Instant lastSignal, Instant sessionStartedAt, Instant approvedAt) {
    Objects.requireNonNull(lastSignal, "lastSignal");
    return Stream.of(lastSignal, sessionStartedAt, approvedAt)
        .filter(Objects::nonNull)
        .max(Instant::compareTo)
        .orElseThrow();
  }

  /** Mais de 15 s sem sinal: exatamente 15 s ainda não desconecta. */
  public static boolean isLost(Instant reference, Instant now) {
    return now.isAfter(disconnectedAt(reference));
  }

  /** Instante em que o limite foi passado, gravado como ocorrência da desconexão (Q-10). */
  public static Instant disconnectedAt(Instant reference) {
    return reference.plus(LIMIT);
  }
}
