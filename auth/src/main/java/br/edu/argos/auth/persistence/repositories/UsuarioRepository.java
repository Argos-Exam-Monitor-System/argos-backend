package br.edu.argos.auth.persistence.repositories;

import br.edu.argos.auth.persistence.entities.Usuario;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Usuários registrados (DER rev. 3, tabela {@code Usuarios}). */
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

  Optional<Usuario> findByIdentitySubject(String identitySubject);

  @Query("select u.id from Usuario u where locate(lower(:name), lower(u.nomeCompleto)) > 0")
  List<UUID> findIdsByName(@Param("name") String name);

  /**
   * Registra o usuário quando nenhuma unicidade de {@code Usuarios} é violada. Duas requisições
   * simultâneas do mesmo usuário não falham: a segunda não insere nada.
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
          INSERT INTO usuarios (id, identity_subject, matricula, nome_completo, criado_em)
          VALUES (:id, :subject, :registration, :name, :createdAt)
          ON CONFLICT DO NOTHING
          """,
      nativeQuery = true)
  int insertIfAbsent(
      @Param("id") UUID id,
      @Param("subject") String subject,
      @Param("registration") String registration,
      @Param("name") String name,
      @Param("createdAt") Instant createdAt);
}
