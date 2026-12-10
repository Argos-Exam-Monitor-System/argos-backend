package br.edu.argos.audit.persistence;

import br.edu.argos.audit.persistence.entities.Auditoria;
import br.edu.argos.audit.usecases.AuditFilter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.UUID;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

/** PK existente garante idempotência concorrente; outras falhas propagam para o registry. */
@Repository
public class AuditRepository {
  private final EntityManager entityManager;

  AuditRepository(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  public void append(Auditoria record) {
    entityManager
        .createNativeQuery(
            """
        INSERT INTO auditoria
          (id, usuario_id, sessao_id, acao, entidade, entidade_id, detalhes, ocorrido_em)
        VALUES (:id, :user, :session, :action, :entity, :entityId, cast(:details as json), :at)
        ON CONFLICT (id) DO NOTHING
        """)
        .setParameter("id", record.id())
        .setParameter("user", record.userId())
        .setParameter("session", record.sessionId())
        .setParameter("action", record.action())
        .setParameter("entity", record.entity())
        .setParameter("entityId", record.entityId())
        .setParameter("details", record.details())
        .setParameter("at", record.occurredAt())
        .executeUpdate();
  }

  public Page<Auditoria> find(AuditFilter filter, int page, int size) {
    var builder = (HibernateCriteriaBuilder) entityManager.getCriteriaBuilder();
    var query = builder.createQuery(Auditoria.class);
    var root = query.from(Auditoria.class);
    query.where(predicates(builder, root, filter));
    query.orderBy(builder.desc(root.get("ocorridoEm")), builder.desc(root.get("id")));
    var items =
        entityManager
            .createQuery(query)
            .setFirstResult(Math.toIntExact((long) page * size))
            .setMaxResults(size)
            .getResultList();
    var count = builder.createQuery(Long.class);
    var counted = count.from(Auditoria.class);
    count.select(builder.count(counted)).where(predicates(builder, counted, filter));
    long total = entityManager.createQuery(count).getSingleResult();
    return new PageImpl<>(items, PageRequest.of(page, size), total);
  }

  private static Predicate[] predicates(
      HibernateCriteriaBuilder builder, Root<Auditoria> root, AuditFilter f) {
    var predicates = new ArrayList<Predicate>();
    if (f.sessionId() != null) {
      predicates.add(builder.equal(root.get("sessaoId"), f.sessionId()));
    }
    if (f.userId() != null) {
      predicates.add(builder.equal(root.get("usuarioId"), f.userId()));
    }
    if (f.sessionTitle() != null) {
      predicates.add(
          builder.gt(
              builder.sql(
                  "strpos((select lower(s.titulo_avaliacao) from sessoes_avaliacao s where s.id = ?), lower(?))",
                  Integer.class,
                  root.<UUID>get("sessaoId"),
                  builder.literal(f.sessionTitle())),
              0));
    }
    if (f.userName() != null) {
      predicates.add(
          builder.gt(
              builder.sql(
                  "strpos((select lower(u.nome_completo) from usuarios u where u.id = ?), lower(?))",
                  Integer.class,
                  root.<UUID>get("usuarioId"),
                  builder.literal(f.userName())),
              0));
    }
    if (f.action() != null) {
      predicates.add(builder.equal(root.get("acao"), f.action()));
    }
    if (f.from() != null) {
      predicates.add(builder.greaterThanOrEqualTo(root.get("ocorridoEm"), f.from()));
    }
    if (f.to() != null) {
      predicates.add(builder.lessThanOrEqualTo(root.get("ocorridoEm"), f.to()));
    }
    return predicates.toArray(Predicate[]::new);
  }
}
