package br.edu.argos.participation.persistence.repositories;

import br.edu.argos.participation.persistence.entities.Participacao;
import br.edu.argos.participation.persistence.entities.TipoStatusParticipacao;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParticipacaoRepository extends JpaRepository<Participacao, UUID> {

  /** {@code SELECT … FOR UPDATE}: bloqueia a linha até o fim da transação. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from Participacao p where p.id = :id")
  Optional<Participacao> findForUpdate(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select p from Participacao p"
          + " where p.sessaoId = :sessionId and p.participanteId = :participantId")
  Optional<Participacao> findBySessionAndParticipantForUpdate(
      @Param("sessionId") UUID sessionId, @Param("participantId") UUID participantId);

  /**
   * Grava o primeiro pedido do par (sessão, participante). Dois pedidos simultâneos não falham: o
   * segundo não insere nada e encontra a participação do primeiro (DER-004).
   */
  @Modifying(flushAutomatically = true)
  @Query(
      value =
          """
          INSERT INTO participacoes (id, sessao_id, participante_id, status_participacao,
              aviso_aceito_em, ingresso_tardio, criado_em)
          VALUES (:id, :sessionId, :participantId, 'pendente', :noticeAcceptedAt, :lateEntry,
              :createdAt)
          ON CONFLICT (sessao_id, participante_id) DO NOTHING
          """,
      nativeQuery = true)
  int insertPendingIfAbsent(
      @Param("id") UUID id,
      @Param("sessionId") UUID sessionId,
      @Param("participantId") UUID participantId,
      @Param("noticeAcceptedAt") Instant noticeAcceptedAt,
      @Param("lateEntry") boolean lateEntry,
      @Param("createdAt") Instant createdAt);

  @Query("select p from Participacao p where p.sessaoId = :sessionId order by p.criadoEm, p.id")
  List<Participacao> findBySession(@Param("sessionId") UUID sessionId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select p from Participacao p"
          + " where p.sessaoId = :sessionId and p.statusParticipacao in :states"
          + " order by p.criadoEm, p.id")
  List<Participacao> findBySessionAndStatesForUpdate(
      @Param("sessionId") UUID sessionId,
      @Param("states") Collection<TipoStatusParticipacao> states);
}
