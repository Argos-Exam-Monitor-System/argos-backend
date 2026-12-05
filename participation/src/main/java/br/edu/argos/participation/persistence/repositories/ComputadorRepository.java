package br.edu.argos.participation.persistence.repositories;

import br.edu.argos.participation.persistence.entities.Computador;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ComputadorRepository extends JpaRepository<Computador, UUID> {

  Optional<Computador> findByIdentificadorHash(String identificadorHash);

  /**
   * Grava o computador quando o hash ainda não existe (DER-002). Dois pedidos simultâneos do mesmo
   * computador não falham: o segundo não insere nada.
   */
  @Modifying(flushAutomatically = true)
  @Query(
      value =
          """
          INSERT INTO computadores (id, identificador_hash, nome_host, criado_em)
          VALUES (:id, :idHash, :hostname, :createdAt)
          ON CONFLICT (identificador_hash) DO NOTHING
          """,
      nativeQuery = true)
  int insertIfAbsent(
      @Param("id") UUID id,
      @Param("idHash") String idHash,
      @Param("hostname") String hostname,
      @Param("createdAt") Instant createdAt);
}
