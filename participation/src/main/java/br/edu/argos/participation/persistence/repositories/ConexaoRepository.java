package br.edu.argos.participation.persistence.repositories;

import br.edu.argos.participation.persistence.entities.Conexao;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConexaoRepository extends JpaRepository<Conexao, UUID> {

  @Query(
      "select c from Conexao c where c.participacaoId in :participationIds"
          + " order by c.ingressadoEm, c.id")
  List<Conexao> findByParticipations(@Param("participationIds") Collection<UUID> participationIds);

  @Query(
      "select c from Conexao c where c.participacaoId = :participationId"
          + " and c.encerradoEm is null order by c.ingressadoEm, c.id")
  List<Conexao> findOpenByParticipation(@Param("participationId") UUID participationId);
}
