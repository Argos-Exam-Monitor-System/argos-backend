package br.edu.argos.monitoring.ports;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.SequenceGap;
import br.edu.argos.monitoring.domain.integrity.KeyDelivery;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Eventos do cliente na tabela {@code eventos} (SPEC-015, seções 7.7 a 7.9). */
public interface ClientEventStore {

  /**
   * Trava a conexão até o fim da transação ({@code pg_advisory_xact_lock}), para que os lotes da
   * mesma conexão sejam processados um por vez, mesmo com várias instâncias (Q-04).
   */
  void lockConnection(UUID connectionId);

  /**
   * Grava com {@code ON CONFLICT DO NOTHING} (B8; RNF-07).
   *
   * @param divergence a API discordou da classificação do cliente (P-06)
   * @return {@code false} quando o {@code id} ou o par (conexão, sequência) já existia
   */
  boolean insert(ClientEvent event, Instant receivedAt, boolean divergence);

  /** O evento com este {@code id} já está gravado. */
  boolean exists(UUID eventId);

  /** Id do evento gravado com a sequência na conexão. */
  Optional<UUID> findIdBySequence(UUID connectionId, long sequence);

  /** Eventos do cliente gravados com as sequências pedidas, por sequência. */
  Map<Long, ClientEvent> findBySequences(UUID connectionId, Collection<Long> sequences);

  /** Entregas da chave HMAC da conexão ({@code hmac_key_reissued}). */
  List<KeyDelivery> findKeyDeliveries(UUID connectionId);

  /** Já há {@code event_chain_broken} de reuso para o evento recusado. */
  boolean hasReuseAlert(UUID connectionId, UUID rejectedEventId);

  /** Sequências que faltam abaixo da maior recebida na conexão, a partir de 1. */
  List<SequenceGap> findGaps(UUID connectionId);

  /** Lacunas já sinalizadas na conexão ({@code event_chain_broken} com {@code sequence_gap}). */
  List<SequenceGap> findReportedGaps(UUID connectionId);

  /** Conexões com evento do cliente recebido desde o instante. */
  Set<UUID> findConnectionsReceivingSince(Instant since);
}
