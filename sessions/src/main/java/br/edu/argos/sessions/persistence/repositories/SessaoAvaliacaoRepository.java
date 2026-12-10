package br.edu.argos.sessions.persistence.repositories;

import br.edu.argos.sessions.persistence.entities.SessaoAvaliacao;
import br.edu.argos.sessions.persistence.entities.StatusSessaoAvaliacao;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessaoAvaliacaoRepository
    extends JpaRepository<SessaoAvaliacao, UUID>, JpaSpecificationExecutor<SessaoAvaliacao> {

  @Query(
      "select s.id from SessaoAvaliacao s where locate(lower(:title), lower(s.tituloAvaliacao)) > 0")
  List<UUID> findIdsByTitle(@Param("title") String title);

  interface Title {
    UUID getId();

    String getTitle();
  }

  @Query("select s.id as id, s.tituloAvaliacao as title from SessaoAvaliacao s where s.id in :ids")
  List<Title> findTitlesByIds(@Param("ids") Collection<UUID> ids);

  /** {@code SELECT … FOR UPDATE}: bloqueia a linha até o fim da transação. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from SessaoAvaliacao s where s.id = :id")
  Optional<SessaoAvaliacao> findForUpdate(@Param("id") UUID id);

  List<SessaoAvaliacao> findAllByStatus(StatusSessaoAvaliacao status);

  Page<SessaoAvaliacao> findAllByProfessorId(UUID professorId, Pageable pageable);

  Page<SessaoAvaliacao> findAllByProfessorIdAndStatus(
      UUID professorId, StatusSessaoAvaliacao status, Pageable pageable);

  @Query(
      "select s.id from SessaoAvaliacao s"
          + " where s.status <> :finished and s.horarioLimite <= :now order by s.horarioLimite")
  List<UUID> findExpiredIds(
      @Param("finished") StatusSessaoAvaliacao finished, @Param("now") Instant now);

  @Query(
      "select s.id from SessaoAvaliacao s"
          + " where s.codigoAcessoHash = :hash and s.status <> :finished")
  List<UUID> findIdsByOpenCodeHash(
      @Param("hash") String hash, @Param("finished") StatusSessaoAvaliacao finished);
}
