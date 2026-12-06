package br.edu.argos.monitoring.api;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Consulta e marcação dos eventos da sessão para a dashboard (SPEC-018, seções 7.5, 7.6 e 7.8,
 * Q-09). A sessão e as conexões vêm de quem chama, como na T51, para o {@code monitoring} não ler
 * tabelas de outro módulo. A autorização é da rota.
 */
public interface SessionEvents {

  /** Vazio quando o evento não existe. */
  Optional<Details> find(UUID eventId);

  /**
   * Página dos eventos das conexões, na ordem da 015-Q-11: recebimento, ocorrência, sequência e id.
   *
   * @param page a partir de 0
   */
  Page list(Collection<UUID> connectionIds, Filter filter, int page, int size);

  /**
   * Marca o alerta como analisado por {@code reviewerId}, uma vez (SPEC-018, Q-04). A primeira
   * marcação publica {@link AlertaAnalisado}.
   */
  Review markReviewed(UUID eventId, UUID reviewerId);

  enum Origin {
    CLIENT,
    SERVER
  }

  enum Classification {
    RECORD,
    ALERT
  }

  /**
   * Filtros da consulta; {@code null} não filtra.
   *
   * @param countsAsAlert {@code true}: alertas e divergências (015-P-06); {@code false}: os demais
   * @param reviewed só alertas, analisados ({@code true}) ou pendentes ({@code false})
   */
  record Filter(Boolean countsAsAlert, Boolean reviewed) {

    public static final Filter NONE = new Filter(null, null);
  }

  record Page(List<Details> items, long totalItems) {

    public Page {
      items = List.copyOf(items);
    }
  }

  /**
   * Evento gravado, sem o HMAC.
   *
   * @param dataJson objeto JSON de {@code dados_evento}
   * @param evidenceId print declarado pelo cliente (015-P-07); vazio sem print
   * @param evidenceSha256 hash declarado do print; vazio sem print
   * @param reviewedBy {@code Usuarios.id} de quem marcou como analisado
   */
  record Details(
      UUID id,
      UUID connectionId,
      Origin origin,
      Long sequence,
      String type,
      Classification classification,
      String blacklistItem,
      Integer blacklistVersion,
      String dataJson,
      Instant occurredAt,
      Instant receivedAt,
      boolean classificationDivergence,
      UUID evidenceId,
      String evidenceSha256,
      Instant reviewedAt,
      UUID reviewedBy) {

    public Details {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(connectionId, "connectionId");
      Objects.requireNonNull(origin, "origin");
      Objects.requireNonNull(type, "type");
      Objects.requireNonNull(classification, "classification");
      Objects.requireNonNull(dataJson, "dataJson");
      Objects.requireNonNull(occurredAt, "occurredAt");
      Objects.requireNonNull(receivedAt, "receivedAt");
    }

    /** Conta como alerta: classificação de alerta ou divergência (015-P-06). */
    public boolean countsAsAlert() {
      return classification == Classification.ALERT || classificationDivergence;
    }
  }

  /** Resultado da marcação. */
  record Review(Outcome outcome, Details event) {

    public enum Outcome {
      /** Marcado agora. */
      REVIEWED,
      /** Já estava marcado; {@code event} traz a marcação original. */
      ALREADY_REVIEWED,
      /** O evento não conta como alerta; nada mudou. */
      NOT_ALERT,
      /** O evento não existe. */
      NOT_FOUND
    }

    public static Review notFound() {
      return new Review(Outcome.NOT_FOUND, null);
    }
  }
}
