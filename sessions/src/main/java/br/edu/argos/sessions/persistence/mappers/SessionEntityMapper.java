package br.edu.argos.sessions.persistence.mappers;

import br.edu.argos.sessions.api.SessionClosure;
import br.edu.argos.sessions.domain.BlacklistVersion;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.persistence.entities.SessaoAvaliacao;
import br.edu.argos.sessions.persistence.entities.StatusSessaoAvaliacao;
import br.edu.argos.sessions.persistence.entities.TipoEncerramentoSessao;
import br.edu.argos.sessions.persistence.entities.VersaoBlacklistSessao;

/** Conversão entre as entidades do DER rev. 3 e o domínio da sessão. */
public final class SessionEntityMapper {

  private SessionEntityMapper() {}

  public static Session toDomain(SessaoAvaliacao entity) {
    return new Session(
        entity.getId(),
        entity.getProfessorId(),
        entity.getPresetId(),
        entity.getTituloAvaliacao(),
        entity.getTurma(),
        entity.getDescricao(),
        status(entity.getStatus()),
        entity.getHorarioLimite(),
        entity.getTipoEncerramento() == null ? null : closure(entity.getTipoEncerramento()),
        entity.getCodigoAcessoHash(),
        entity.getCodigoAcessoGeradoEm(),
        entity.getBlacklistVersaoAtual(),
        entity.getCriadoEm(),
        entity.getIniciadoEm(),
        entity.getFinalizadoEm());
  }

  /** Copia o estado da sessão para a entidade, nova ou já carregada. */
  public static SessaoAvaliacao apply(Session session, SessaoAvaliacao entity) {
    entity.update(
        session.presetId(),
        session.title(),
        session.classGroup(),
        session.description(),
        status(session.status()),
        session.deadline(),
        session.closure() == null ? null : tipoEncerramento(session.closure()),
        session.codeHash(),
        session.codeGeneratedAt(),
        session.blacklistVersion(),
        session.startedAt(),
        session.endedAt());
    return entity;
  }

  public static BlacklistVersion toDomain(VersaoBlacklistSessao entity) {
    return new BlacklistVersion(
        entity.getId(),
        entity.getSessaoId(),
        entity.getVersao(),
        entity.getConteudo(),
        entity.getAssinatura(),
        entity.getCriadoEm());
  }

  public static VersaoBlacklistSessao toEntity(BlacklistVersion version) {
    return new VersaoBlacklistSessao(
        version.id(),
        version.sessionId(),
        version.version(),
        version.content(),
        version.signature(),
        version.createdAt());
  }

  public static StatusSessaoAvaliacao status(SessionStatus status) {
    return switch (status) {
      case CREATED -> StatusSessaoAvaliacao.criada;
      case IN_PROGRESS -> StatusSessaoAvaliacao.em_andamento;
      case FINISHED -> StatusSessaoAvaliacao.finalizada;
    };
  }

  private static SessionStatus status(StatusSessaoAvaliacao status) {
    return switch (status) {
      case criada -> SessionStatus.CREATED;
      case em_andamento -> SessionStatus.IN_PROGRESS;
      case finalizada -> SessionStatus.FINISHED;
    };
  }

  private static SessionClosure closure(TipoEncerramentoSessao tipo) {
    return switch (tipo) {
      case professor -> SessionClosure.TEACHER;
      case horario_limite -> SessionClosure.DEADLINE;
    };
  }

  private static TipoEncerramentoSessao tipoEncerramento(SessionClosure closure) {
    return switch (closure) {
      case TEACHER -> TipoEncerramentoSessao.professor;
      case DEADLINE -> TipoEncerramentoSessao.horario_limite;
    };
  }
}
