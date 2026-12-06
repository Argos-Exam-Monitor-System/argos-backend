package br.edu.argos.participation.persistence.repositories;

import br.edu.argos.participation.persistence.entities.Conexao;
import br.edu.argos.participation.persistence.entities.TipoStatusConexao;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConexaoRepository extends JpaRepository<Conexao, UUID> {

  @Query(
      "select c from Conexao c where c.participacaoId in :participationIds"
          + " order by c.ingressadoEm, c.id")
  List<Conexao> findByParticipations(@Param("participationIds") Collection<UUID> participationIds);

  /** {@code SELECT … FOR UPDATE}: heartbeat e detecção de presença não se cruzam. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from Conexao c where c.id = :id")
  Optional<Conexao> findForUpdate(@Param("id") UUID id);

  @Query(
      "select c from Conexao c where c.participacaoId in :participationIds"
          + " and c.encerradoEm is null and c.statusConexao = :online order by c.ingressadoEm, c.id")
  List<Conexao> findOnlineByParticipations(
      @Param("participationIds") Collection<UUID> participationIds,
      @Param("online") TipoStatusConexao online);

  @Query(
      "select c from Conexao c where c.participacaoId = :participationId"
          + " and c.encerradoEm is null order by c.ingressadoEm, c.id")
  List<Conexao> findOpenByParticipation(@Param("participationId") UUID participationId);
}
