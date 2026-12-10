package br.edu.argos.sessions.persistence;

import br.edu.argos.sessions.domain.BlacklistVersion;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.persistence.entities.SessaoAvaliacao;
import br.edu.argos.sessions.persistence.entities.StatusSessaoAvaliacao;
import br.edu.argos.sessions.persistence.mappers.SessionEntityMapper;
import br.edu.argos.sessions.persistence.repositories.SessaoAvaliacaoRepository;
import br.edu.argos.sessions.persistence.repositories.VersaoBlacklistSessaoRepository;
import br.edu.argos.sessions.ports.SessionFilter;
import br.edu.argos.sessions.ports.SessionPage;
import br.edu.argos.sessions.ports.SessionStore;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Sessões e versões da blacklist nas tabelas {@code sessoes_avaliacao} e {@code versoes_…}. */
@Repository
class JpaSessionStore implements SessionStore {

  private static final Sort NEWEST_FIRST =
      Sort.by(Sort.Order.desc("criadoEm"), Sort.Order.desc("id"));

  private final SessaoAvaliacaoRepository sessions;
  private final VersaoBlacklistSessaoRepository versions;
  private final EntityManager entityManager;
  private final JdbcClient jdbc;

  JpaSessionStore(
      SessaoAvaliacaoRepository sessions,
      VersaoBlacklistSessaoRepository versions,
      EntityManager entityManager,
      JdbcClient jdbc) {
    this.sessions = sessions;
    this.versions = versions;
    this.entityManager = entityManager;
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Session> find(UUID id) {
    return sessions.findById(id).map(SessionEntityMapper::toDomain);
  }

  @Override
  public List<UUID> findIdsByTitle(String title) {
    return sessions.findIdsByTitle(title);
  }

  @Override
  public Map<UUID, String> findTitlesByIds(Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return sessions.findTitlesByIds(ids).stream()
        .collect(
            Collectors.toUnmodifiableMap(
                SessaoAvaliacaoRepository.Title::getId, SessaoAvaliacaoRepository.Title::getTitle));
  }

  @Override
  public Optional<Session> findForUpdate(UUID id) {
    return sessions.findForUpdate(id).map(SessionEntityMapper::toDomain);
  }

  @Override
  public Optional<Instant> lockEnd(UUID id) {
    // A sessão pode já estar no contexto JPA por uma consulta da conexão. O escalar
    // devolve o valor do banco depois que um encerramento concorrente soltar o lock.
    return jdbc.sql("SELECT finalizado_em FROM sessoes_avaliacao WHERE id = :id FOR SHARE")
        .param("id", id)
        .query(
            (row, index) ->
                Optional.ofNullable(row.getObject(1, OffsetDateTime.class))
                    .map(OffsetDateTime::toInstant))
        .single();
  }

  @Override
  public void save(Session session) {
    sessions
        .findById(session.id())
        .ifPresentOrElse(
            entity -> SessionEntityMapper.apply(session, entity),
            () ->
                entityManager.persist(
                    SessionEntityMapper.apply(
                        session,
                        new SessaoAvaliacao(
                            session.id(), session.teacherId(), session.createdAt()))));
  }

  @Override
  public void saveBlacklistVersion(BlacklistVersion version) {
    entityManager.persist(SessionEntityMapper.toEntity(version));
  }

  @Override
  public Optional<BlacklistVersion> findBlacklistVersion(UUID sessionId, int version) {
    return versions.findBySessaoIdAndVersao(sessionId, version).map(SessionEntityMapper::toDomain);
  }

  @Override
  public void saveBlacklistSignature(UUID versionId, String signature) {
    versions
        .findById(versionId)
        .orElseThrow(() -> new IllegalStateException("Versão da blacklist inexistente."))
        .setAssinatura(signature);
  }

  @Override
  public List<Session> findInProgress() {
    return sessions.findAllByStatus(StatusSessaoAvaliacao.em_andamento).stream()
        .map(SessionEntityMapper::toDomain)
        .toList();
  }

  @Override
  public SessionPage findByTeacher(UUID teacherId, SessionStatus status, int page, int size) {
    var request = PageRequest.of(page, size, NEWEST_FIRST);
    var result =
        status == null
            ? sessions.findAllByProfessorId(teacherId, request)
            : sessions.findAllByProfessorIdAndStatus(
                teacherId, SessionEntityMapper.status(status), request);
    return new SessionPage(
        result.getContent().stream().map(SessionEntityMapper::toDomain).toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  public SessionPage findAll(SessionFilter filter, int page, int size) {
    var result = sessions.findAll(matching(filter), PageRequest.of(page, size, NEWEST_FIRST));
    return new SessionPage(
        result.getContent().stream().map(SessionEntityMapper::toDomain).toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  /**
   * Critérios opcionais (SPEC-023, Q-13): só os filtros presentes entram na consulta, sem parâmetro
   * nulo para o PostgreSQL inferir o tipo.
   */
  private static Specification<SessaoAvaliacao> matching(SessionFilter filter) {
    return (root, query, builder) -> {
      var predicates = new ArrayList<Predicate>();
      if (filter.teacherId() != null) {
        predicates.add(builder.equal(root.get("professorId"), filter.teacherId()));
      }
      if (filter.classGroup() != null) {
        predicates.add(
            builder.equal(
                builder.lower(builder.trim(root.<String>get("turma"))),
                filter.classGroup().toLowerCase(Locale.ROOT)));
      }
      if (filter.createdFrom() != null) {
        predicates.add(
            builder.greaterThanOrEqualTo(root.<Instant>get("criadoEm"), filter.createdFrom()));
      }
      if (filter.createdTo() != null) {
        predicates.add(builder.lessThan(root.<Instant>get("criadoEm"), filter.createdTo()));
      }
      if (filter.status() != null) {
        predicates.add(
            builder.equal(root.get("status"), SessionEntityMapper.status(filter.status())));
      }
      return builder.and(predicates.toArray(Predicate[]::new));
    };
  }

  @Override
  public List<UUID> findExpired(Instant now) {
    return sessions.findExpiredIds(StatusSessaoAvaliacao.finalizada, now);
  }

  @Override
  public boolean isCodeInUse(String codeHash) {
    return !sessions.findIdsByOpenCodeHash(codeHash, StatusSessaoAvaliacao.finalizada).isEmpty();
  }

  @Override
  public Optional<UUID> findOpenByCodeHash(String codeHash) {
    return sessions.findIdsByOpenCodeHash(codeHash, StatusSessaoAvaliacao.finalizada).stream()
        .findFirst();
  }
}
