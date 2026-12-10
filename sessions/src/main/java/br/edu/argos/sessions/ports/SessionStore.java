package br.edu.argos.sessions.ports;

import br.edu.argos.sessions.domain.BlacklistVersion;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Armazenamento das sessões e das versões da blacklist. */
public interface SessionStore {

  Optional<Session> find(UUID id);

  List<UUID> findIdsByTitle(String title);

  Map<UUID, String> findTitlesByIds(Collection<UUID> ids);

  /**
   * Sessão com bloqueio de escrita até o fim da transação, para que duas transições simultâneas
   * (por exemplo, o encerramento pelo professor e o automático) não se sobreponham.
   */
  Optional<Session> findForUpdate(UUID id);

  /** Lê o encerramento efetivo sob bloqueio compartilhado da linha da sessão. */
  Optional<Instant> lockEnd(UUID id);

  /** Grava a sessão nova ou o novo estado da existente. */
  void save(Session session);

  void saveBlacklistVersion(BlacklistVersion version);

  /** Versão da blacklist da sessão. */
  Optional<BlacklistVersion> findBlacklistVersion(UUID sessionId, int version);

  /** Grava a assinatura de uma versão existente (SPEC-011, P-01; SPEC-014, Q-09). */
  void saveBlacklistSignature(UUID versionId, String signature);

  /** Sessões em andamento (SPEC-014, seção 7.6). */
  List<Session> findInProgress();

  /** Sessões do professor, das mais recentes para as mais antigas. */
  SessionPage findByTeacher(UUID teacherId, SessionStatus status, int page, int size);

  /**
   * Sessões de todos os professores que atendem ao filtro, das mais recentes para as mais antigas
   * (SPEC-023, Q-07).
   */
  SessionPage findAll(SessionFilter filter, int page, int size);

  /** Ids das sessões não finalizadas com o horário-limite atingido. */
  List<UUID> findExpired(Instant now);

  /** Uma sessão não finalizada já usa o código (PT-PD-18). */
  boolean isCodeInUse(String codeHash);

  /** Id da sessão não finalizada com o código. */
  Optional<UUID> findOpenByCodeHash(String codeHash);
}
